export type SupporterTierId = "MONTHLY" | "LIFETIME";
export type CheckoutMethodId = "PIX" | "CARD";
export type OrderStatus = "PENDING" | "APPROVED" | "FULFILLED" | "REJECTED" | "EXPIRED";

export interface SupporterPlan {
  readonly tier: SupporterTierId;
  readonly name: string;
  readonly badge: string;
  readonly amountBrl: number;
  readonly description: string;
}

export interface SupporterPlansResponse {
  readonly enabled: boolean;
  readonly currency: string;
  readonly monthlyDays: number;
  readonly plans: readonly SupporterPlan[];
  readonly perks: readonly string[];
}

export interface SupporterPlayerLookup {
  readonly found: boolean;
  readonly playerName?: string;
  readonly activeTier?: SupporterTierId | null;
  readonly activeExpiresAt?: string | null;
  readonly error?: string;
}

export interface SupporterOrder {
  readonly orderId: string;
  readonly playerName: string;
  readonly tier: SupporterTierId;
  readonly paymentMethod: string;
  readonly amountBrl: number;
  readonly status: OrderStatus;
  readonly pixQrCode: string | null;
  readonly pixQrBase64: string | null;
  readonly checkoutUrl: string | null;
  readonly createdAt: string | null;
  readonly expiresAt: string | null;
  readonly approvedAt: string | null;
  readonly fulfilledAt: string | null;
}

export interface CheckoutInput {
  readonly nick: string;
  readonly email: string;
  readonly tier: SupporterTierId;
  readonly method: CheckoutMethodId;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

async function parseErrorMessage(response: Response, fallback: string): Promise<string> {
  try {
    const raw: unknown = await response.json();
    if (isRecord(raw) && typeof raw.error === "string" && raw.error.trim()) {
      return raw.error.trim();
    }
  } catch {
    return fallback;
  }
  return fallback;
}

export function formatBrl(amount: number): string {
  return new Intl.NumberFormat("pt-BR", {
    style: "currency",
    currency: "BRL",
  }).format(amount);
}

export async function fetchSupporterPlans(): Promise<SupporterPlansResponse> {
  const response = await fetch("./api/supporter/plans", {
    headers: { Accept: "application/json" },
    cache: "no-store",
  });
  if (!response.ok) {
    throw new Error(await parseErrorMessage(response, `HTTP ${response.status}`));
  }
  const raw: unknown = await response.json();
  if (!isRecord(raw) || !Array.isArray(raw.plans)) {
    throw new Error("Resposta inesperada de /api/supporter/plans");
  }
  return raw as unknown as SupporterPlansResponse;
}

export async function lookupSupporterPlayer(nick: string): Promise<SupporterPlayerLookup> {
  const encoded = encodeURIComponent(nick.trim());
  const response = await fetch(`./api/supporter/player?nick=${encoded}`, {
    headers: { Accept: "application/json" },
    cache: "no-store",
  });
  const raw: unknown = await response.json().catch(() => null);
  if (response.ok && isRecord(raw) && raw.found === true) {
    return raw as unknown as SupporterPlayerLookup;
  }
  const error =
    isRecord(raw) && typeof raw.error === "string" && raw.error.trim()
      ? raw.error.trim()
      : "Nick ainda não encontrado na Clareira.";
  return { found: false, error };
}

export async function createSupporterCheckout(input: CheckoutInput): Promise<SupporterOrder> {
  const response = await fetch("./api/supporter/checkout", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
    },
    body: JSON.stringify(input),
  });
  if (!response.ok) {
    throw new Error(await parseErrorMessage(response, "Não foi possível gerar o pagamento agora."));
  }
  const raw: unknown = await response.json();
  if (!isRecord(raw) || typeof raw.orderId !== "string") {
    throw new Error("Resposta inválida do servidor de pagamentos.");
  }
  return raw as unknown as SupporterOrder;
}

export async function fetchSupporterOrder(orderId: string, sync = true): Promise<SupporterOrder> {
  const qs = sync ? "?sync=1" : "";
  const response = await fetch(`./api/supporter/orders/${encodeURIComponent(orderId)}${qs}`, {
    headers: { Accept: "application/json" },
    cache: "no-store",
  });
  if (!response.ok) {
    throw new Error(await parseErrorMessage(response, "Pedido não encontrado."));
  }
  const raw: unknown = await response.json();
  if (!isRecord(raw) || typeof raw.orderId !== "string") {
    throw new Error("Resposta inválida ao consultar pedido.");
  }
  return raw as unknown as SupporterOrder;
}
