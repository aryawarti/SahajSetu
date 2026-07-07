package com.sahajsetu.ai.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * The two AI capabilities of Phase 1, built on Spring AI:
 *
 *  ask()     — Mode 1, stateless Q&A over the corpus, WITH retrieval-confidence gating.
 *  explain() — phrases a deterministic eligibility verdict in plain language,
 *              grounded in the service's own corpus. Never changes the verdict.
 *
 * Spring AI gives us the ChatClient (→ Ollama) and VectorStore (→ pgvector)
 * abstractions — swapping the LLM provider or vector DB is now configuration,
 * not code. The gating logic and prompts stay ours: they ARE the product.
 */
@Service
public class RagService {

    private static final Logger log = LoggerFactory.getLogger(RagService.class);

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final double similarityThreshold;
    private final int topK;

    public RagService(ChatClient.Builder chatClientBuilder,
                      VectorStore vectorStore,
                      @Value("${sahajsetu.rag.similarity-threshold}") double similarityThreshold,
                      @Value("${sahajsetu.rag.top-k}") int topK) {
        this.chatClient = chatClientBuilder.build();
        this.vectorStore = vectorStore;
        this.similarityThreshold = similarityThreshold;
        this.topK = topK;
    }

    public record Answer(String answer, boolean grounded, List<String> sources) {}

    /**
     * Assistant Q&A. The gating rule is the point (spec §7.6): the similarity threshold
     * is pushed into the vector search itself, so an empty result literally means
     * "nothing relevant exists in the official corpus" — and then we DECLINE rather
     * than let the LLM answer from its own knowledge. Wrong-but-confident answers
     * about government rules are worse than an honest "I don't cover that yet."
     */
    public Answer ask(String question, String language) {
        List<Document> chunks = vectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .build());

        if (chunks == null || chunks.isEmpty()) {
            log.info("Gated question (nothing above threshold {}): '{}'", similarityThreshold, question);
            return new Answer(declineMessage(language), false, List.of());
        }

        String context = chunks.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n---\n"));

        List<String> sources = chunks.stream()
                .map(doc -> String.valueOf(doc.getMetadata().get(CorpusIngestor.META_CORPUS_REF)))
                .distinct()
                .toList();

        String prompt = """
                You are SahajSetu, a careful assistant that helps Indian citizens with government services.

                Answer the citizen's question using ONLY the official information below.
                If the information does not fully answer the question, say what you know and \
                state plainly what you don't know. Never invent rules, amounts, or deadlines.
                Answer in %s, in simple everyday language a non-expert understands. Be concise.

                OFFICIAL INFORMATION:
                %s

                CITIZEN'S QUESTION: %s
                """.formatted(languageName(language), context, question);

        String answer = chatClient.prompt().user(prompt).call().content();
        return new Answer(answer, true, sources);
    }

    public record ExplainRequest(
            String serviceName,
            String corpusRef,
            String verdict,
            List<String> passedReasons,
            List<String> failedReasons,
            List<String> missingReasons,
            String language
    ) {}

    /**
     * The verdict and its reasons arrive ALREADY DECIDED by the eligibility engine.
     * The LLM's only job is to phrase them kindly and clearly, with corpus context
     * for accurate wording. Retrieval is filtered to that service's own corpus via
     * metadata (filterExpression), so explanations never mix schemes up.
     */
    public String explain(ExplainRequest request) {
        List<Document> chunks = vectorStore.similaritySearch(SearchRequest.builder()
                .query(request.serviceName() + " eligibility rules")
                .topK(2)
                .filterExpression("%s == '%s'".formatted(CorpusIngestor.META_CORPUS_REF, request.corpusRef()))
                .build());

        String context = chunks == null ? "" : chunks.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n---\n"));

        String prompt = """
                You are SahajSetu, explaining a government-service eligibility result to a citizen.

                The decision below was made by deterministic rules and is FINAL — do not question \
                or change it, only explain it. Speak directly to the citizen ("you"). Be warm, \
                clear and brief (3-5 sentences). Answer in %s.

                Service: %s
                Decision: %s
                Conditions met: %s
                Conditions failed: %s
                Information still needed: %s

                Background from official rules (for accurate wording only):
                %s

                Explain the decision and, if anything failed or is missing, tell the citizen \
                what they can do next.
                """.formatted(
                languageName(request.language()),
                request.serviceName(),
                request.verdict(),
                String.join("; ", request.passedReasons()),
                String.join("; ", request.failedReasons()),
                String.join("; ", request.missingReasons()),
                context.isBlank() ? "(none available)" : context);

        return chatClient.prompt().user(prompt).call().content();
    }

    private String declineMessage(String language) {
        if ("hi".equals(language)) {
            return "माफ़ कीजिए, इस विषय की आधिकारिक जानकारी अभी मेरे पास नहीं है, इसलिए मैं अनुमान लगाकर "
                    + "गलत जानकारी नहीं दूँगा। मैं फ़िलहाल आय प्रमाण पत्र और पोस्ट-मैट्रिक छात्रवृत्ति जैसी "
                    + "सेवाओं में मदद कर सकता हूँ। इस प्रश्न के लिए संबंधित विभाग की हेल्पलाइन या आधिकारिक "
                    + "पोर्टल सबसे सही स्रोत रहेगा।";
        }
        return "Sorry — I don't have official information on that topic yet, and I won't guess about "
                + "government rules. I can currently help with the services I know (like the Income "
                + "Certificate and Post-Matric Scholarship). For this question, the department's "
                + "helpline or official portal is your best source.";
    }

    private String languageName(String code) {
        return switch (code == null ? "en" : code) {
            case "hi" -> "Hindi (Devanagari script)";
            default -> "English";
        };
    }
}
