---
name: Aurora Hub
description: Every event is a line of light. A broken line is a delivery that stopped.
colors:
  ground: "#08090d"
  raised: "#12141b"
  ink: "#f2f4f8"
  soft: "#a8aebb"
  faint: "#8f95a3"
  line: "#22252f"
  line-strong: "#646a7b"
  coral: "#ff7a66"
  amber: "#ffc46b"
  teal: "#96f0e1"
  lavender: "#d2d2f5"
  button-hover: "#ffffff"
  ground-line: "#3a3e4b"
  selection: "#2d5a56"
typography:
  display:
    fontFamily: Instrument Sans
    fontSize: clamp(2.375rem, 1.55rem + 3.4vw, 3.75rem)
    fontWeight: 500
    lineHeight: 1.04
    letterSpacing: -0.04em
  title:
    fontFamily: Instrument Sans
    fontSize: clamp(1.75rem, 1.4rem + 1.5vw, 2.5rem)
    fontWeight: 500
    lineHeight: 1.1
    letterSpacing: -0.035em
  heading:
    fontFamily: Instrument Sans
    fontSize: 1.25rem
    fontWeight: 600
    lineHeight: 1.3
    letterSpacing: -0.02em
  body:
    fontFamily: Instrument Sans
    fontSize: 1rem
    fontWeight: 400
    lineHeight: 1.45
  price:
    fontFamily: Instrument Sans
    fontSize: clamp(3rem, 2rem + 4vw, 4.75rem)
  lead:
    fontFamily: Instrument Sans
    fontSize: 1.125rem
  caption:
    fontFamily: Instrument Sans
    fontSize: 0.9375rem
  axis:
    fontFamily: Instrument Sans
    fontSize: 0.875rem
rounded:
  focus: 4px
  tag: 6px
  control: 8px
---

# Design System: Aurora Hub

## Overview

An integration hub is judged by what did not arrive. The curtain (`components/Curtain.tsx`) draws every event of the period as one vertical line on a near-black ground, so a day of work is one picture and the one failure in it cannot hide. The same curtain carries the sales page, the checkout and the panel.

## The line

- **Place:** when the event was created.
- **Height:** how long it took to arrive, on a logarithmic scale from 0.2 to 20 seconds.
- **Teal to lavender:** arrived first time. The hue only follows the time of day.
- **Amber:** arrived after more than one attempt.
- **Coral, broken:** stopped, and waits for a person. Always full height.
- **Pulsing:** still on its way.

When an event changes state, its line changes in place: a replayed event heals.

## Colors

Coral and amber mean stopped and repeated, on the curtain and in text, and are used for nothing else except form errors in coral. Teal is also the focus ring. **Soft** (#a8aebb) is secondary text and **faint** (#8f95a3) is for captions. The main button is ink on ground, never a color.

## Typography

Instrument Sans, with tabular figures. The panel headline states the situation in two lines: how many arrived, and what stopped where.

## Layout

- Margins from 20px to 56px. Navigation is a line of text above the page.
- Lists are rows with hairlines. No cards, no sidebar.
- On the panel, the curtain spans the page. Below it, the selected event sits beside the list, or above it on a phone.

## Do's and Don'ts

- Do keep color for state. State is also written in words, in the list and in the detail.
- Do keep the curtain usable without a mouse: one tab stop, arrow keys to move, Enter to choose.
- Don't smooth, group or average the lines. Each one is a real event.
- Don't add glow, gradients behind text, or a second chart.
