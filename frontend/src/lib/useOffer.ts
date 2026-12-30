import type { Offer } from "./types";
import { useLive } from "./useLive";

/** The price comes from the API, never from the page. */
export function useOffer() {
  const { data, error } = useLive<Offer>("/api/catalog/offer", 300_000);
  return { offer: data?.offer ?? null, error };
}
