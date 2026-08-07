import { Redis } from "@upstash/redis";

export type LaunchEvent = {
  eventId: string;
  startedAt: number;
  progressDurationMs: number;
  celebrationDurationMs: number;
  receivedAt: number;
};

const LATEST_EVENT_KEY = "carts:launch:latest";
const EVENT_KEY_PREFIX = "carts:launch:event:";
const EVENT_TTL_SECONDS = 24 * 60 * 60;

let redisClient: Redis | null = null;

export function getRedis(): Redis {
  if (redisClient) return redisClient;

  const url = process.env.UPSTASH_REDIS_REST_URL?.trim();
  const token = process.env.UPSTASH_REDIS_REST_TOKEN?.trim();
  if (!url || !token) {
    throw new Error(
      "Upstash Redis is not configured. Add UPSTASH_REDIS_REST_URL and UPSTASH_REDIS_REST_TOKEN in Vercel.",
    );
  }

  redisClient = new Redis({ url, token });
  return redisClient;
}

export async function saveLaunchEvent(event: LaunchEvent): Promise<LaunchEvent> {
  const redis = getRedis();
  const eventKey = `${EVENT_KEY_PREFIX}${event.eventId}`;
  const existing = await redis.get<LaunchEvent>(eventKey);
  const storedEvent = existing ?? event;

  if (!existing) {
    await redis.set(eventKey, event, { ex: EVENT_TTL_SECONDS });
  }
  await redis.set(LATEST_EVENT_KEY, storedEvent, { ex: EVENT_TTL_SECONDS });

  return storedEvent;
}

export async function getLatestLaunchEvent(): Promise<LaunchEvent | null> {
  return (await getRedis().get<LaunchEvent>(LATEST_EVENT_KEY)) ?? null;
}

export async function getLaunchEvent(eventId: string): Promise<LaunchEvent | null> {
  return (await getRedis().get<LaunchEvent>(`${EVENT_KEY_PREFIX}${eventId}`)) ?? null;
}
