"use client";

import { useEffect, useRef, useState, type CSSProperties, type KeyboardEvent, type PointerEvent, type ReactNode } from "react";
import type { Light, Tone } from "@/lib/light";

type Props = {
  lights: Light[];
  height: number;
  phoneHeight?: number;
  /** Width of a line in pixels, for a curtain with a single one. */
  thickness?: number;
  /** Without `onSelect` the curtain is only a picture. */
  onSelect?: (id: string) => void;
  selectedId?: string | null;
  tag?: (id: string) => ReactNode;
  label?: string;
};

type Size = { width: number; height: number };
type Rgb = [number, number, number];

const TEAL: Rgb = [150, 240, 225];
const LAVENDER: Rgb = [210, 210, 245];
const COLORS: Partial<Record<Tone, Rgb>> = { repeated: [255, 196, 107], stopped: [255, 122, 102] };
const GROW_MS = 700;
const AIM_PX = 14;

/**
 * Every event as a vertical line of light. A line grows when it first appears and again when its state
 * changes, so a replayed event is seen healing. Drawn on a canvas: a week can hold thousands of them.
 */
export function Curtain({ lights, height, phoneHeight, thickness, selectedId = null, onSelect, tag, label }: Props) {
  const frame = useRef<HTMLDivElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);
  const born = useRef(new Map<string, number>());
  const [size, setSize] = useState<Size | null>(null);
  const [hovered, setHovered] = useState<string | null>(null);

  useEffect(() => {
    const element = frame.current;
    if (!element) return;
    const observer = new ResizeObserver(() => setSize({ width: element.clientWidth, height: element.clientHeight }));
    observer.observe(element);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    const context = canvas.current?.getContext("2d");
    if (!context || !canvas.current || !size) return;
    const still = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const ratio = window.devicePixelRatio || 1;
    canvas.current.width = Math.round(size.width * ratio);
    canvas.current.height = Math.round(size.height * ratio);
    context.scale(ratio, ratio);

    const now = performance.now();
    const first = born.current.size === 0;
    const keys = new Set(lights.map(keyOf));
    for (const key of [...born.current.keys()]) if (!keys.has(key)) born.current.delete(key);
    for (const light of lights) {
      // The first curtain opens from left to right; later lines grow where they fall.
      if (!born.current.has(keyOf(light))) born.current.set(keyOf(light), first ? now + light.at * 500 : now);
    }

    // Stopped lines go last, over their neighbours, so the break is never filled in.
    const layers = [...lights.filter((light) => light.tone !== "stopped"), ...lights.filter((light) => light.tone === "stopped")];
    const focus = hovered ?? selectedId;
    let request = 0;
    const draw = (time: number) => {
      context.clearRect(0, 0, size.width, size.height);
      let busy = false;
      for (const light of layers) {
        const age = still ? 1 : Math.min(1, Math.max(0, (time - (born.current.get(keyOf(light)) ?? 0)) / GROW_MS));
        if (age < 1 || (light.tone === "moving" && !still)) busy = true;
        paint(context, light, size, {
          thin: thickness ?? (size.width < 600 ? 1.25 : 2),
          grown: 1 - (1 - age) ** 4,
          focused: focus === light.id,
          dimmed: focus !== null && focus !== light.id,
          pulse: light.tone === "moving" && !still ? 0.55 + 0.45 * Math.sin(time / 260) : 1,
        });
      }
      if (busy) request = requestAnimationFrame(draw);
    };
    request = requestAnimationFrame(draw);
    return () => cancelAnimationFrame(request);
  }, [lights, size, thickness, hovered, selectedId]);

  const style = { "--curtain": `${height}px`, "--curtain-phone": phoneHeight && `${phoneHeight}px` } as CSSProperties;
  if (!onSelect) {
    return <div ref={frame} className="curtain" style={style} aria-hidden><canvas ref={canvas} /></div>;
  }

  function nearest(event: PointerEvent): string | null {
    const box = event.currentTarget.getBoundingClientRect();
    const x = event.clientX - box.left;
    let best: string | null = null;
    let distance = AIM_PX;
    for (const light of lights) {
      // Stopped and repeated lines are the ones people aim for, so they win over their neighbours.
      const away = Math.abs(light.at * box.width - x) - (light.tone === "stopped" ? 8 : light.tone === "repeated" ? 2 : 0);
      if (away < distance) [best, distance] = [light.id, away];
    }
    return best;
  }

  function onKeyDown(event: KeyboardEvent) {
    const steps: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, Home: -Infinity, End: Infinity };
    const step = steps[event.key];
    if (step && lights.length) {
      event.preventDefault();
      const ordered = [...lights].sort((a, b) => a.at - b.at);
      const current = ordered.findIndex((light) => light.id === (hovered ?? selectedId));
      const next = current < 0 ? ordered.length - 1 : Math.min(ordered.length - 1, Math.max(0, current + step));
      setHovered(ordered[next].id);
    } else if (event.key === "Enter" && hovered) {
      onSelect?.(hovered);
    } else if (event.key === "Escape") {
      setHovered(null);
    }
  }

  const pointed = lights.find((light) => light.id === hovered);
  return (
    <div
      ref={frame}
      className="curtain live"
      style={style}
      role="application"
      aria-label={label}
      tabIndex={0}
      onPointerMove={(event) => setHovered(nearest(event))}
      onPointerLeave={() => setHovered(null)}
      onClick={(event) => {
        const id = nearest(event as unknown as PointerEvent);
        if (id) onSelect(id);
      }}
      onKeyDown={onKeyDown}
      onBlur={() => setHovered(null)}
    >
      <canvas ref={canvas} />
      <div role="status">
        {pointed && size && tag && <div className="tag" style={tagPosition(pointed, size)}>{tag(pointed.id)}</div>}
      </div>
    </div>
  );
}

const keyOf = (light: Light) => `${light.id}:${light.tone}`;

/** Beside the top of the line, on whichever side has room. */
function tagPosition(light: Light, size: Size): CSSProperties {
  const x = light.at * size.width;
  const y = Math.max(0, size.height * (1 - light.reach) - 6);
  return { transform: light.at > 0.5 ? `translate(calc(${x - 12}px - 100%), ${y}px)` : `translate(${x + 14}px, ${y}px)` };
}

function paint(
  context: CanvasRenderingContext2D,
  light: Light,
  size: Size,
  { thin, grown, focused, dimmed, pulse }: { thin: number; grown: number; focused: boolean; dimmed: boolean; pulse: number },
) {
  const base = size.height;
  const tall = (size.height - 4) * light.reach * grown;
  const color = COLORS[light.tone] ?? TEAL.map((from, index) => from + (LAVENDER[index] - from) * light.at);
  const rgba = (alpha: number) => `rgba(${color.map(Math.round).join(",")},${alpha})`;

  const x = Math.min(size.width - thin, light.at * size.width);

  if (light.tone === "stopped") {
    // It came down solid, broke, and never touched the ground.
    const width = thin + (focused ? 2 : 1);
    const left = Math.min(size.width - width, x);
    context.clearRect(left - 3, 0, width + 6, base);
    context.fillStyle = rgba(1);
    context.fillRect(left, base - tall, width, tall * 0.5);
    for (let dash = 0; dash < 5; dash += 1) context.fillRect(left, base - tall * (0.44 - dash * 0.08), width, 6);
    return;
  }

  const strength = (dimmed ? 0.5 : 1) * pulse;
  const gradient = context.createLinearGradient(0, base - tall, 0, base);
  gradient.addColorStop(0, rgba(focused ? 0.9 : 0));
  gradient.addColorStop(0.55, rgba(focused ? 0.95 : 0.35 * strength));
  gradient.addColorStop(1, rgba(focused ? 1 : 0.95 * strength));
  context.fillStyle = gradient;
  context.fillRect(x, base - tall, focused ? thin + 1 : thin, tall);
}
