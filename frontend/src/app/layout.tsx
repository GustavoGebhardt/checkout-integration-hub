import type { Metadata } from "next";
import { Fraunces, Source_Sans_3 } from "next/font/google";
import { LocaleProvider } from "@/lib/i18n";
import "./globals.css";

const display = Fraunces({ subsets: ["latin"], variable: "--font-display" });
const sans = Source_Sans_3({ subsets: ["latin"], variable: "--font-sans" });

export const metadata: Metadata = {
  title: "Aurora Hub · Integrações Confiáveis",
  description: "Projeto pessoal de demonstração: checkout e hub de integrações idempotentes.",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="pt-BR">
      <body className={`${display.variable} ${sans.variable}`}>
        <LocaleProvider>{children}</LocaleProvider>
      </body>
    </html>
  );
}
