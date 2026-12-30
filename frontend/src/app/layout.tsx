import type { Metadata, Viewport } from "next";
import { Instrument_Sans } from "next/font/google";
import "./globals.css";

const instrument = Instrument_Sans({ subsets: ["latin"], variable: "--font-instrument" });

export const metadata: Metadata = {
  title: { default: "Integrações Confiáveis | Aurora Hub", template: "%s | Aurora Hub" },
  description: "Projeto pessoal de demonstração: checkout e hub de integrações idempotentes.",
};

export const viewport: Viewport = { themeColor: "#08090d", colorScheme: "dark" };

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="pt-BR" className={instrument.variable}>
      <body>{children}</body>
    </html>
  );
}
