import { isLaunchRequestAuthorized } from "@/lib/launch-auth";
import { saveLaunchEvent, type LaunchEvent } from "@/lib/launch-events";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

const responseHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "Content-Type, X-Launch-Token",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Cache-Control": "no-store",
};

function json(data: unknown, status = 200) {
  return Response.json(data, { status, headers: responseHeaders });
}

function validDuration(value: unknown) {
  return Number.isInteger(value) && Number(value) >= 500 && Number(value) <= 30_000;
}

export async function OPTIONS() {
  return new Response(null, { status: 204, headers: responseHeaders });
}

export async function POST(request: Request) {
  if (!isLaunchRequestAuthorized(request)) {
    return json({ error: "Unauthorized launch request." }, 401);
  }

  try {
    const payload = (await request.json()) as {
      eventId?: unknown;
      startedAt?: unknown;
      progressDurationMs?: unknown;
      celebrationDurationMs?: unknown;
    };

    const eventId = typeof payload.eventId === "string" ? payload.eventId.trim() : "";
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(eventId)) {
      return json({ error: "A valid eventId is required." }, 400);
    }
    if (!Number.isInteger(payload.startedAt)) {
      return json({ error: "startedAt must be an integer timestamp." }, 400);
    }
    if (!validDuration(payload.progressDurationMs) || !validDuration(payload.celebrationDurationMs)) {
      return json({ error: "Sequence durations are outside the supported range." }, 400);
    }

    const receivedAt = Date.now();
    const clientStartedAt = Number(payload.startedAt);
    const event: LaunchEvent = {
      eventId,
      startedAt:
        Math.abs(clientStartedAt - receivedAt) <= 60_000 ? clientStartedAt : receivedAt,
      progressDurationMs: Number(payload.progressDurationMs),
      celebrationDurationMs: Number(payload.celebrationDurationMs),
      receivedAt,
    };

    const storedEvent = await saveLaunchEvent(event);
    return json({ accepted: true, event: storedEvent }, 202);
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unexpected launch error.";
    return json({ error: message }, 500);
  }
}
