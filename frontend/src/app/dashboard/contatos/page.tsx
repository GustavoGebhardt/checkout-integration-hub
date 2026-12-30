import type { Metadata } from "next";
import { Contacts } from "@/screens/Records";

export const metadata: Metadata = { title: "Contatos" };

export default function Page() {
  return <Contacts />;
}
