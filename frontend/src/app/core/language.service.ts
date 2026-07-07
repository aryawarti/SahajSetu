import { Injectable, signal } from '@angular/core';

/**
 * Frontend half of the i18n design (spec §11.5):
 *  - UI labels come from per-language dictionaries below (translation resources).
 *  - The active language is sent to the backend as the X-Language header, where
 *    the LanguageResolver applies it at the AI/content edges.
 *  - Business logic (here and on the server) never branches on language.
 *
 * Adding a language = adding a dictionary + a switch option. Nothing else changes.
 */
@Injectable({ providedIn: 'root' })
export class LanguageService {

  readonly lang = signal<'en' | 'hi'>(
    (localStorage.getItem('sahajsetu.lang') as 'en' | 'hi') ?? 'en');

  toggle(): void {
    this.lang.set(this.lang() === 'en' ? 'hi' : 'en');
    localStorage.setItem('sahajsetu.lang', this.lang());
  }

  /** t('nav.vault') → label in the active language, falling back to English. */
  t(key: string): string {
    return TRANSLATIONS[this.lang()][key] ?? TRANSLATIONS['en'][key] ?? key;
  }
}

const en: Record<string, string> = {
  'app.tagline': 'The easy bridge between you and the government',
  'nav.home': 'Home',
  'nav.schemes': 'Schemes',
  'nav.vault': 'My Documents',
  'nav.track': 'Track',
  'nav.logout': 'Log out',
  'auth.login': 'Log in',
  'auth.register': 'Create account',
  'auth.email': 'Email',
  'auth.password': 'Password',
  'auth.fullName': 'Full name',
  'auth.toggleToRegister': 'New here? Create an account',
  'auth.toggleToLogin': 'Already have an account? Log in',

  'home.namaste': 'Namaste',
  'home.whatToday': 'What do you need help with today?',
  'home.searchPlaceholder': 'Tell me your problem — "I lost my PAN", "I need a scholarship"…',
  'home.quickActions': 'Quick actions',
  'home.findSchemes': 'Find schemes for me',
  'home.getCertificate': 'Get a certificate',
  'home.uploadDocument': 'Upload a document',
  'home.inProgress': 'In progress',
  'home.needsAttention': 'Needs attention',
  'home.noApplications': 'No applications yet — find a scheme to get started.',
  'home.allCaughtUp': 'All caught up — nothing needs your attention.',

  'dash.profile': 'Your profile',
  'dash.profileHint': 'Built automatically from your documents. Highlighted fields need your confirmation.',
  'dash.confirm': 'Confirm',
  'dash.empty': 'No profile details yet — upload a document to get started.',
  'dash.addField': 'Add / correct a detail',
  'dash.fieldValue': 'Value',
  'dash.save': 'Save',

  'schemes.title': 'Schemes matched to you',
  'schemes.subtitle': 'Checked against your profile — best matches first.',
  'schemes.apply': 'Start application',
  'schemes.details': 'Why?',
  'schemes.tracking': 'View in Track',
  'verdict.ELIGIBLE': 'Eligible',
  'verdict.NOT_ELIGIBLE': 'Not eligible',
  'verdict.NEEDS_INFO': 'Check needed',

  'apply.checklist': 'Document checklist',
  'apply.have': 'From vault · ready',
  'apply.missing': 'Missing',
  'apply.getItFirst': 'Get it first →',
  'apply.uploadIt': 'Upload it →',
  'apply.form': 'Pre-filled application form',
  'apply.formHint': 'Filled from your profile. Review everything — you stay in control.',
  'apply.fromProfile': 'from your profile',
  'apply.steps': 'How to submit',
  'apply.assistNote': 'SahajSetu prepares your application but never submits it for you.',
  'apply.blocked': 'Blocked: you need the document above first.',
  'apply.saveForm': 'Save form',
  'apply.markSubmitted': 'I submitted it at the official portal',

  'track.title': 'My applications',
  'track.empty': 'Nothing tracked yet — start an application from Schemes.',
  'track.deadline': 'Deadline',
  'track.days': 'days left',
  'track.blockedNeeds': 'Blocked: needs',
  'track.timeline': 'Timeline',
  'track.underReview': 'Department is reviewing',
  'track.markUnderReview': 'Department accepted it',
  'track.markCompleted': 'It was issued / approved',
  'track.markRejected': 'It was rejected',
  'track.notifications': 'Notifications',

  'status.PREPARING': 'Preparing',
  'status.READY_TO_SUBMIT': 'Ready to submit',
  'status.SUBMITTED': 'Submitted',
  'status.UNDER_REVIEW': 'Under review',
  'status.COMPLETED': 'Completed',
  'status.REJECTED': 'Rejected',

  'vault.title': 'My Documents',
  'vault.subtitle': 'Upload once, reuse everywhere. Files are processed automatically.',
  'vault.type': 'Document type',
  'vault.upload': 'Upload',
  'vault.refresh': 'Refresh status',
  'vault.empty': 'No documents yet.',

  'assistant.title': 'SahajSetu Assistant',
  'assistant.placeholder': 'Ask about any government service…',
  'assistant.send': 'Ask',
  'assistant.grounded': 'Answer grounded in official rules',
  'assistant.declined': 'Outside my current knowledge — no guessing',
  'loading': 'Loading…',
};

const hi: Record<string, string> = {
  'app.tagline': 'आपके और सरकार के बीच सहज सेतु',
  'nav.home': 'होम',
  'nav.schemes': 'योजनाएँ',
  'nav.vault': 'मेरे दस्तावेज़',
  'nav.track': 'ट्रैक',
  'nav.logout': 'लॉग आउट',
  'auth.login': 'लॉग इन',
  'auth.register': 'खाता बनाएँ',
  'auth.email': 'ईमेल',
  'auth.password': 'पासवर्ड',
  'auth.fullName': 'पूरा नाम',
  'auth.toggleToRegister': 'नए हैं? खाता बनाएँ',
  'auth.toggleToLogin': 'पहले से खाता है? लॉग इन करें',

  'home.namaste': 'नमस्ते',
  'home.whatToday': 'आज आपको किस चीज़ में मदद चाहिए?',
  'home.searchPlaceholder': 'अपनी समस्या बताइए — "मेरा PAN खो गया", "मुझे छात्रवृत्ति चाहिए"…',
  'home.quickActions': 'त्वरित कार्य',
  'home.findSchemes': 'मेरे लिए योजनाएँ खोजें',
  'home.getCertificate': 'प्रमाण पत्र बनवाएँ',
  'home.uploadDocument': 'दस्तावेज़ अपलोड करें',
  'home.inProgress': 'प्रगति में',
  'home.needsAttention': 'ध्यान दें',
  'home.noApplications': 'अभी कोई आवेदन नहीं — शुरू करने के लिए योजना खोजें।',
  'home.allCaughtUp': 'सब अद्यतन है — किसी चीज़ पर ध्यान देने की ज़रूरत नहीं।',

  'dash.profile': 'आपकी प्रोफ़ाइल',
  'dash.profileHint': 'आपके दस्तावेज़ों से अपने आप बनी। चिह्नित फ़ील्ड की पुष्टि आवश्यक है।',
  'dash.confirm': 'पुष्टि करें',
  'dash.empty': 'अभी कोई विवरण नहीं — शुरू करने के लिए दस्तावेज़ अपलोड करें।',
  'dash.addField': 'विवरण जोड़ें / सुधारें',
  'dash.fieldValue': 'मान',
  'dash.save': 'सहेजें',

  'schemes.title': 'आपसे मेल खाती योजनाएँ',
  'schemes.subtitle': 'आपकी प्रोफ़ाइल से जाँची गई — सबसे उपयुक्त पहले।',
  'schemes.apply': 'आवेदन शुरू करें',
  'schemes.details': 'क्यों?',
  'schemes.tracking': 'ट्रैक में देखें',
  'verdict.ELIGIBLE': 'पात्र',
  'verdict.NOT_ELIGIBLE': 'अपात्र',
  'verdict.NEEDS_INFO': 'जाँच आवश्यक',

  'apply.checklist': 'दस्तावेज़ चेकलिस्ट',
  'apply.have': 'वॉल्ट से · तैयार',
  'apply.missing': 'नहीं है',
  'apply.getItFirst': 'पहले यह बनवाएँ →',
  'apply.uploadIt': 'अपलोड करें →',
  'apply.form': 'पहले से भरा आवेदन फॉर्म',
  'apply.formHint': 'आपकी प्रोफ़ाइल से भरा गया। सब कुछ जाँच लें — नियंत्रण आपके पास है।',
  'apply.fromProfile': 'प्रोफ़ाइल से',
  'apply.steps': 'जमा कैसे करें',
  'apply.assistNote': 'सहजसेतु आवेदन तैयार करता है, पर उसे आपकी ओर से कभी जमा नहीं करता।',
  'apply.blocked': 'रुका हुआ: पहले ऊपर वाला दस्तावेज़ चाहिए।',
  'apply.saveForm': 'फॉर्म सहेजें',
  'apply.markSubmitted': 'मैंने आधिकारिक पोर्टल पर जमा कर दिया',

  'track.title': 'मेरे आवेदन',
  'track.empty': 'अभी कुछ ट्रैक नहीं हो रहा — योजनाओं से आवेदन शुरू करें।',
  'track.deadline': 'अंतिम तिथि',
  'track.days': 'दिन शेष',
  'track.blockedNeeds': 'रुका हुआ: चाहिए',
  'track.timeline': 'समयरेखा',
  'track.underReview': 'विभाग समीक्षा कर रहा है',
  'track.markUnderReview': 'विभाग ने स्वीकार किया',
  'track.markCompleted': 'जारी / स्वीकृत हो गया',
  'track.markRejected': 'अस्वीकृत हो गया',
  'track.notifications': 'सूचनाएँ',

  'status.PREPARING': 'तैयारी में',
  'status.READY_TO_SUBMIT': 'जमा करने के लिए तैयार',
  'status.SUBMITTED': 'जमा किया गया',
  'status.UNDER_REVIEW': 'समीक्षा में',
  'status.COMPLETED': 'पूर्ण',
  'status.REJECTED': 'अस्वीकृत',

  'vault.title': 'मेरे दस्तावेज़',
  'vault.subtitle': 'एक बार अपलोड करें, हर जगह उपयोग करें। फ़ाइलें अपने आप प्रोसेस होती हैं।',
  'vault.type': 'दस्तावेज़ का प्रकार',
  'vault.upload': 'अपलोड',
  'vault.refresh': 'स्थिति ताज़ा करें',
  'vault.empty': 'अभी कोई दस्तावेज़ नहीं।',

  'assistant.title': 'सहजसेतु सहायक',
  'assistant.placeholder': 'किसी भी सरकारी सेवा के बारे में पूछें…',
  'assistant.send': 'पूछें',
  'assistant.grounded': 'उत्तर आधिकारिक नियमों पर आधारित है',
  'assistant.declined': 'मेरी वर्तमान जानकारी से बाहर — कोई अनुमान नहीं',
  'loading': 'लोड हो रहा है…',
};

const TRANSLATIONS: Record<'en' | 'hi', Record<string, string>> = { en, hi };
