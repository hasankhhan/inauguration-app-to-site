import { getRedis } from "@/lib/launch-events";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

export async function GET() {
  try {
    const response = await getRedis().ping();
    return Response.json(
      { ok: response === "PONG", storage: "connected" },
      { headers: { "Cache-Control": "no-store" } },
    );
  } catch (error) {
    const message = error instanceof Error ? error.message : "Health check failed.";
    return Response.json(
      { ok: false, storage: "unavailable", error: message },
      { status: 503, headers: { "Cache-Control": "no-store" } },
    );
  }
}
