import { getLatestLaunchEvent } from "@/lib/launch-events";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

export async function GET() {
  try {
    const event = await getLatestLaunchEvent();
    return Response.json(
      { event },
      { headers: { "Cache-Control": "no-store" } },
    );
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unable to read the latest launch.";
    return Response.json({ error: message }, { status: 500 });
  }
}
