type PaymentErrorBody = {
  message?: unknown;
  error?: unknown;
  details?: unknown;
  fields?: unknown;
  violations?: unknown;
};

type AxiosLikeError = {
  response?: {
    data?: PaymentErrorBody;
  };
  message?: unknown;
};

function asRecord(value: unknown): Record<string, unknown> | null {
  return value && typeof value === "object" && !Array.isArray(value)
    ? (value as Record<string, unknown>)
    : null;
}

function asText(value: unknown): string | null {
  return typeof value === "string" && value.trim() ? value.trim() : null;
}

function collectRecordMessages(value: unknown): string[] {
  const record = asRecord(value);
  if (!record) return [];

  return Object.values(record)
    .map(asText)
    .filter((message): message is string => Boolean(message));
}

function uniqueMessages(messages: Array<string | null | undefined>) {
  const seen = new Set<string>();

  return messages.filter((message): message is string => {
    if (!message) return false;
    const normalized = message.toLowerCase();
    if (seen.has(normalized)) return false;
    seen.add(normalized);
    return true;
  });
}

export function getPaymentResponseMessage(data: unknown, fallback: string) {
  const body = asRecord(data);
  if (!body) return fallback;

  const messages = uniqueMessages([
    asText(body.message),
    asText(body.error),
    asText(body.details),
    ...collectRecordMessages(body.fields),
    ...collectRecordMessages(body.violations),
  ]);

  return messages.length ? messages.join(" ") : fallback;
}

export function getPaymentErrorMessage(error: unknown, fallback: string) {
  const err = error as AxiosLikeError;

  return getPaymentResponseMessage(
    err?.response?.data,
    asText(err?.message) ?? fallback
  );
}
