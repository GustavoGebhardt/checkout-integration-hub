import type { Metadata } from "next";
import { Sales } from "@/screens/Records";

export const metadata: Metadata = { title: "Vendas" };

export default function Page() {
  return <Sales />;
}
