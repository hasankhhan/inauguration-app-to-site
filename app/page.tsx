"use client";

/* eslint-disable jsx-a11y/media-has-caption -- These audio elements contain non-speech celebration effects. */

import { DotLottieReact, DotLottieWorkerReact } from "@lottiefiles/dotlottie-react";
import type { DotLottie } from "@lottiefiles/dotlottie-web";
import { useCallback, useEffect, useRef, useState } from "react";
import { TARGET_URL } from "./launch-config";

type LaunchEvent = {
  eventId: string;
  startedAt: number;
  progressDurationMs: number;
  celebrationDurationMs: number;
  receivedAt: number;
};

type DisplayPhase =
  | "idle"
  | "curtain"
  | "bismillah"
  | "countdown"
  | "celebration"
  | "transition";

const CURTAIN_OPEN_MS = 1500;
const MIN_PRE_CELEBRATION_MS = 9200;
const COUNTDOWN_MS = 3300;
const REDIRECT_TRANSITION_MS = 900;
const PERFORMANCE_RENDER_CONFIG = {
  autoResize: true,
  devicePixelRatio: 1,
  freezeOnOffscreen: true,
  quality: 82,
} as const;

async function fetchEvent(path: string): Promise<LaunchEvent | null> {
  const response = await fetch(path, { cache: "no-store" });
  if (!response.ok) throw new Error("Launch service unavailable");
  const data = (await response.json()) as { event?: LaunchEvent | null };
  return data.event ?? null;
}

export default function Home() {
  const [phase, setPhase] = useState<DisplayPhase>("idle");
  const [activeEvent, setActiveEvent] = useState<LaunchEvent | null>(null);
  const [elapsedMs, setElapsedMs] = useState(0);
  const baselineEventId = useRef<string | null | undefined>(undefined);
  const redirectStarted = useRef(false);
  const confettiAudio = useRef<HTMLAudioElement>(null);
  const fireworkAudio = useRef<HTMLAudioElement>(null);
  const applauseAudio = useRef<HTMLAudioElement>(null);
  const celebrationSoundPlayed = useRef(false);
  const curtainPlayer = useRef<DotLottie | null>(null);
  const phaseRef = useRef<DisplayPhase>(phase);

  const setCurtainPlayer = useCallback((player: DotLottie | null) => {
    curtainPlayer.current = player;
    if (!player) return;
    player.setFrame(0);
    if (phaseRef.current === "curtain") player.play();
    else player.pause();
  }, []);

  useEffect(() => {
    phaseRef.current = phase;
    const player = curtainPlayer.current;
    if (!player) return;
    if (phase === "curtain") {
      player.setFrame(0);
      player.play();
    } else if (phase === "idle") {
      player.pause();
      player.setFrame(0);
    }
  }, [phase]);

  useEffect(() => {
    const armAudio = () => {
      [confettiAudio.current, fireworkAudio.current, applauseAudio.current].forEach((audio) => {
        if (!audio) return;
        const intendedVolume = audio.dataset.volume ? Number(audio.dataset.volume) : 0.7;
        audio.volume = 0.001;
        const playback = audio.play();
        if (!playback) return;
        void playback
          .then(() => {
            window.setTimeout(() => {
              audio.pause();
              audio.currentTime = 0;
              audio.volume = intendedVolume;
            }, 24);
          })
          .catch(() => {
            audio.volume = intendedVolume;
          });
      });
    };

    window.addEventListener("pointerdown", armAudio, { once: true });
    window.addEventListener("keydown", armAudio, { once: true });
    return () => {
      window.removeEventListener("pointerdown", armAudio);
      window.removeEventListener("keydown", armAudio);
    };
  }, []);

  useEffect(() => {
    let cancelled = false;
    let hasActiveEvent = false;
    let pollTimer: ReturnType<typeof setTimeout> | undefined;
    const eventId = new URLSearchParams(window.location.search).get("eventId");

    const poll = async () => {
      try {
        const event = eventId
          ? await fetchEvent(`/api/event?eventId=${encodeURIComponent(eventId)}`)
          : await fetchEvent("/api/latest");
        if (cancelled) return;

        if (eventId && event) {
          hasActiveEvent = true;
          setActiveEvent(event);
        } else if (!eventId && baselineEventId.current === undefined) {
          baselineEventId.current = event?.eventId ?? null;
        } else if (!eventId && event && event.eventId !== baselineEventId.current) {
          baselineEventId.current = event.eventId;
          hasActiveEvent = true;
          setActiveEvent(event);
        }
      } catch {
        setPhase("idle");
      } finally {
        if (!cancelled && !hasActiveEvent) {
          pollTimer = setTimeout(poll, eventId ? 300 : 350);
        }
      }
    };

    void poll();
    return () => {
      cancelled = true;
      if (pollTimer) clearTimeout(pollTimer);
    };
  }, []);

  useEffect(() => {
    if (!activeEvent) return;
    let frame = 0;
    const playbackStartedAt = performance.now();

    const tick = (now: number) => {
      const elapsed = Math.max(0, now - playbackStartedAt);
      const preCelebrationMs = Math.max(
        activeEvent.progressDurationMs,
        MIN_PRE_CELEBRATION_MS,
      );
      const countdownStartsAt = preCelebrationMs - COUNTDOWN_MS;
      setElapsedMs(elapsed);

      if (elapsed < CURTAIN_OPEN_MS) {
        setPhase("curtain");
      } else if (elapsed < countdownStartsAt) {
        setPhase("bismillah");
      } else if (elapsed < preCelebrationMs) {
        setPhase("countdown");
      } else if (elapsed < preCelebrationMs + activeEvent.celebrationDurationMs) {
        setPhase("celebration");
      } else if (
        elapsed <
        preCelebrationMs + activeEvent.celebrationDurationMs + REDIRECT_TRANSITION_MS
      ) {
        setPhase("transition");
      } else if (!redirectStarted.current) {
        redirectStarted.current = true;
        window.location.assign(TARGET_URL);
        return;
      }

      frame = window.requestAnimationFrame(tick);
    };

    tick(performance.now());
    return () => window.cancelAnimationFrame(frame);
  }, [activeEvent]);

  useEffect(() => {
    if (phase !== "celebration" || celebrationSoundPlayed.current) return;
    celebrationSoundPlayed.current = true;

    const confetti = confettiAudio.current;
    const fireworks = fireworkAudio.current;
    const applause = applauseAudio.current;
    if (confetti) {
      confetti.currentTime = 0;
      confetti.volume = 0.9;
      confetti.playbackRate = 0.96;
      void confetti.play().catch(() => undefined);
    }
    if (applause) {
      applause.currentTime = 0;
      applause.volume = 0.88;
      void applause.play().catch(() => undefined);
    }

    const fireworksTimer = window.setTimeout(() => {
      if (!fireworks) return;
      fireworks.currentTime = 0;
      fireworks.volume = 0.64;
      fireworks.playbackRate = 1.03;
      void fireworks.play().catch(() => undefined);
    }, 135);

    return () => window.clearTimeout(fireworksTimer);
  }, [phase]);

  const preCelebrationMs = activeEvent
    ? Math.max(activeEvent.progressDurationMs, MIN_PRE_CELEBRATION_MS)
    : MIN_PRE_CELEBRATION_MS;
  const countdownStartsAt = preCelebrationMs - COUNTDOWN_MS;
  const countdownWindow = COUNTDOWN_MS;
  const countdownSlot = countdownWindow / 3;
  const countdown = Math.max(
    1,
    Math.min(3, 3 - Math.floor((elapsedMs - countdownStartsAt) / countdownSlot)),
  );
  const isActive = phase !== "idle";
  const showOfficialCopy = phase === "idle" || phase === "curtain";

  return (
    <main className={`launch-shell phase-${phase}`} aria-label="Inauguration display">
      <audio
        ref={confettiAudio}
        src="/audio/confetti-cannon.mp3"
        preload="auto"
        data-volume="0.9"
        aria-hidden="true"
      />
      <audio
        ref={fireworkAudio}
        src="/audio/firework-pops.mp3"
        preload="auto"
        data-volume="0.64"
        aria-hidden="true"
      />
      <audio
        ref={applauseAudio}
        src="/audio/applause.mp3"
        preload="auto"
        data-volume="0.88"
        aria-hidden="true"
      />
      {isActive && <div className="ceremony-glow" aria-hidden="true" />}

      {(phase === "idle" || phase === "curtain") && (
        <div className="lottie-layer curtains-layer" aria-hidden="true">
          <DotLottieReact
            src="/lottie/curtains.lottie"
            autoplay={false}
            loop={false}
            speed={0.42}
            layout={{ fit: "cover", align: [0.5, 0.5] }}
            renderConfig={PERFORMANCE_RENDER_CONFIG}
            dotLottieRefCallback={setCurtainPlayer}
            className="lottie-canvas"
          />
        </div>
      )}

      {showOfficialCopy && (
        <section className="official-launch-copy" aria-label="Official C-ARTS portal launch">
          <div className="launch-letterhead">
            <p className="organization-name">
              Center for Autism Rehabilitation and Training Sindh (C-ARTS)
            </p>
            <span className="official-divider" aria-hidden="true" />
            <p className="chief-guest">
              <span>Chief Guest</span>
              <strong>Her Excellency Aseefa Bhutto Zardari</strong>
            </p>
            <p className="guest-title">First Lady of the Islamic Republic of Pakistan</p>
          </div>

          <h1 className="portal-title">
            C-ARTS Digital Transformation <em>Portal</em>
          </h1>

          <p className="initiative-footer">
            C-ARTS Digital Transformation Initiative <span aria-hidden="true">·</span> 2026
          </p>
        </section>
      )}

      {(phase === "bismillah" || phase === "countdown") && (
        <section className="moment-stage" aria-live="assertive">
          <p className="bismillah" lang="ar" dir="rtl">
            بِسْمِ اللَّهِ الرَّحْمَنِ الرَّحِيمِ
          </p>
          {phase === "countdown" && (
            <strong className="countdown" key={countdown} aria-label={`${countdown}`}>
              {countdown}
            </strong>
          )}
        </section>
      )}

      {phase === "celebration" && (
        <>
          <div className="celebration-core" aria-hidden="true">
            <span />
            <span />
            <span />
          </div>
          <div className="lottie-layer poppers-layer" aria-hidden="true">
            <div className="popper-slot popper-left">
              <DotLottieWorkerReact
                src="/lottie/party-poppers.lottie"
                autoplay
                loop={false}
                layout={{ fit: "contain", align: [0.5, 1] }}
                renderConfig={PERFORMANCE_RENDER_CONFIG}
                className="lottie-canvas"
              />
            </div>
            <div className="popper-slot popper-right">
              <DotLottieWorkerReact
                src="/lottie/party-poppers.lottie"
                autoplay
                loop={false}
                layout={{ fit: "contain", align: [0.5, 1] }}
                renderConfig={PERFORMANCE_RENDER_CONFIG}
                className="lottie-canvas"
              />
            </div>
          </div>
          <div className="lottie-layer confetti-layer" aria-hidden="true">
            <DotLottieWorkerReact
              src="/lottie/confetti.lottie"
              autoplay
              loop={false}
              speed={0.96}
              layout={{ fit: "cover", align: [0.5, 0.5] }}
              renderConfig={PERFORMANCE_RENDER_CONFIG}
              className="lottie-canvas"
            />
          </div>
        </>
      )}

      {phase === "transition" && (
        <div className="redirect-transition" aria-hidden="true">
          <span className="transition-orbit" />
          <span className="transition-flare" />
        </div>
      )}
    </main>
  );
}
