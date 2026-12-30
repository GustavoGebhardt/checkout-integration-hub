import type { Metadata } from "next";
import { Suspense } from "react";
import { Events } from "@/screens/Events";

export const metadata: Metadata = { title: "Eventos" };

export default function Page() {
  // Which order to open comes in the address, unknown when the page is built.
  return <Suspense><Events /></Suspense>;
}
