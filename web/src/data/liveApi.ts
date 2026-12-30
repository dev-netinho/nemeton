export interface LiveWeeklyBoss {
  readonly key: string;
  readonly name: string;
  readonly relic: string;
  readonly trophy: string;
  readonly accentHex: string;
  readonly bonusPoints: number;
}

export interface LiveSeasonInfo {
  readonly key: string;
  readonly weeklyBoss: LiveWeeklyBoss;
  readonly supplyDropTimes: readonly string[];
}

export interface LiveSummary {
  readonly activeClans: number;
  readonly activeTrophies: number;
  readonly totalBossKills: number;
  readonly activeMarketListings: number;
  readonly activeSupporters: number;
  readonly activeSieges: number;
}

export interface LiveChampion {
  readonly seasonKey: string;
  readonly clanName: string;
  readonly clanTag: string;
  readonly totalPoints: number;
  readonly members: readonly string[];
  readonly crownedAt: string | null;
}

export interface LiveLeaderboardRow {
  readonly rank: number;
  readonly clanName: string;
  readonly clanTag: string;
  readonly warState: string;
  readonly members: number;
  readonly activeTrophies: number;
  readonly trophyPoints: number;
  readonly bossPoints: number;
  readonly siegePoints: number;
  readonly defensePoints: number;
  readonly totalPoints: number;
}

export interface LiveBossKill {
  readonly bossKey: string;
  readonly bossName: string;
  readonly trophyName: string;
  readonly accentHex: string;
  readonly killerName: string;
  readonly clanName: string | null;
  readonly clanTag: string | null;
  readonly participantsCount: number;
  readonly killedAt: string | null;
}

export interface LiveSupporter {
  readonly playerName: string;
  readonly tier: string;
  readonly titleLabel: string;
  readonly startHex: string;
  readonly endHex: string;
  readonly startedAt: string | null;
}

export interface LiveSnapshot {
  readonly generatedAt: string;
  readonly timezone: string;
  readonly season: LiveSeasonInfo;
  readonly summary: LiveSummary;
  readonly reigningChampion: LiveChampion | null;
  readonly leaderboard: readonly LiveLeaderboardRow[];
  readonly bossKills: readonly LiveBossKill[];
  readonly supporters: readonly LiveSupporter[];
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

export async function fetchLiveSnapshot(signal?: AbortSignal): Promise<LiveSnapshot> {
  const response = await fetch("./api/live", {
    headers: { Accept: "application/json" },
    cache: "no-store",
    signal,
  });
  if (!response.ok) {
    throw new Error(`HTTP ${response.status}`);
  }
  const raw: unknown = await response.json();
  if (!isRecord(raw) || !isRecord(raw.season) || !isRecord(raw.summary)) {
    throw new Error("Formato inesperado de /api/live");
  }
  return raw as unknown as LiveSnapshot;
}

export function formatLiveDateTime(iso: string | null): string {
  if (!iso) {
    return "—";
  }
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  return new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  }).format(parsed);
}

export function formatLiveTime(iso: string): string {
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return "";
  }
  return new Intl.DateTimeFormat("pt-BR", {
    hour: "2-digit",
    minute: "2-digit",
  }).format(parsed);
}
