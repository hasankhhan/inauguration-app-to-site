import type { Metadata } from "next";
import { headers } from "next/headers";
import "./globals.css";

export async function generateMetadata(): Promise<Metadata> {
  const requestHeaders = await headers();
  const host = requestHeaders.get("x-forwarded-host") ?? requestHeaders.get("host");
  const forwardedProtocol = requestHeaders.get("x-forwarded-proto");
  const protocol = forwardedProtocol ?? (host?.startsWith("localhost") ? "http" : "https");
  const origin = host ? `${protocol}://${host}` : "https://inauguration-app-to-site.vercel.app";
  const previewUrl = `${origin}/og.png`;

  return {
    title: "c-arts",
    description: "A synchronized inauguration display controlled by the Boom Button Android app.",
    icons: { icon: "/favicon.svg", shortcut: "/favicon.svg" },
    openGraph: {
      title: "c-arts",
      description: "The synchronized inauguration moment.",
      type: "website",
      url: origin,
      images: [{ url: previewUrl, width: 1730, height: 909, alt: "Bismillah inauguration display" }],
    },
    twitter: {
      card: "summary_large_image",
      title: "c-arts",
      description: "The synchronized inauguration moment.",
      images: [previewUrl],
    },
  };
}

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
