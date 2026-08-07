import { timingSafeEqual } from "node:crypto";

export function isLaunchRequestAuthorized(request: Request): boolean {
  const expected = process.env.LAUNCH_API_TOKEN?.trim();
  if (!expected) return true;

  const supplied = request.headers.get("x-launch-token")?.trim() ?? "";
  const expectedBytes = Buffer.from(expected);
  const suppliedBytes = Buffer.from(supplied);
  return (
    expectedBytes.length === suppliedBytes.length &&
    timingSafeEqual(expectedBytes, suppliedBytes)
  );
}
