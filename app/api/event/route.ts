import { getLaunchEvent } from "@/lib/launch-events";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

export async function GET(request: Request) {
  const eventId = new URL(request.url).searchParams.get("eventId")?.trim() ?? "";
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(eventId)) {
    return Response.json({ error: "A valid eventId is required." }, { status: 400 });
  }

  try {
    const event = await getLaunchEvent(eventId);
    return Response.json(
      { event },
      { headers: { "Cache-Control": "no-store" } },
    );
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unable to read the launch event.";
    return Response.json({ error: message }, { status: 500 });
  }
}
