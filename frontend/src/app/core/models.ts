/** Shapes returned by the backend services (mirrors their DTOs). */

export interface AuthResponse {
  token: string;
  citizenId: string;
  fullName: string;
}

export interface ProfileField {
  key: string;
  value: string;
  source: 'MANUAL' | 'DOCUMENT' | 'DIGILOCKER';
  confidence: number;
  verified: boolean;
  needsConfirmation: boolean;
}

export interface RuleResult {
  field: string;
  op: string;
  expected: string | null;
  actual: string | null;
  status: 'PASS' | 'FAIL' | 'MISSING_DATA';
  reason: string;
}

export interface Verdict {
  serviceId: string;
  name: string;
  description: string;
  verdict: 'ELIGIBLE' | 'NOT_ELIGIBLE' | 'NEEDS_INFO';
  rules: RuleResult[];
  explanation: string | null;
}

export interface ChecklistItem {
  type: string;
  name: string;
  have: boolean;
}

export interface Checklist {
  serviceId: string;
  items: ChecklistItem[];
  complete: boolean;
}

export interface PrefilledField {
  key: string;
  label: string;
  type: string;
  required: boolean;
  value: string | null;
  fromProfile: boolean;
}

export interface ProcessStep {
  step: number;
  text: string;
}

export interface PrefilledForm {
  serviceId: string;
  fields: PrefilledField[];
  processSteps: ProcessStep[];
  submissionMode: string;
  submissionNote: string;
}

export interface VaultDocument {
  id: string;
  type: string;
  filename: string;
  source: string;
  status: 'PROCESSING' | 'PROCESSED' | 'FAILED';
  confidence: number;
  failureReason: string | null;
  uploadedAt: string;
}

export interface AssistantAnswer {
  answer: string;
  grounded: boolean;
  sources: string[];
}

export interface IntentResult {
  type: 'SERVICE' | 'QUESTION' | 'OUT_OF_SCOPE';
  serviceId: string | null;
  reply: string;
}

export interface ChecklistItemV2 {
  type: string;
  nameEn: string;
  nameHi: string;
  have: boolean;
  issuedByServiceId: string | null;
}

export interface Application {
  id: string;
  serviceId: string;
  serviceName: string;
  status: 'PREPARING' | 'READY_TO_SUBMIT' | 'SUBMITTED' | 'UNDER_REVIEW' | 'COMPLETED' | 'REJECTED';
  deadline: string | null;
  daysToDeadline: number | null;
  checklistComplete: boolean;
  blockedByServiceId: string | null;
  blockedByServiceName: string | null;
  checklist: ChecklistItemV2[];
  formDataJson: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface TimelineEntry {
  fromStatus: string | null;
  toStatus: string;
  at: string;
}

export interface AppNotification {
  id: string;
  type: 'DOCUMENT_PROCESSED' | 'STATUS_CHANGED' | 'DEADLINE_REMINDER';
  message: string;
  read: boolean;
  createdAt: string;
}
