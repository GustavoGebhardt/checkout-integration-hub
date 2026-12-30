"use client";

import { useCallback, useState } from "react";
import { api } from "./api";
import type { Page } from "./types";
import { useAction, useLive } from "./useLive";

const SIZE = 30;

/**
 * A list that grows a page at a time. The first page keeps refreshing; rows that move to a later page
 * because new ones arrived are recognized by id and shown once.
 */
export function usePages<T extends { id: string }>(path: string) {
  const first = useLive<Page<T>>(`${path}?size=${SIZE}`, 15_000);
  const [older, setOlder] = useState<T[]>([]);
  const [next, setNext] = useState(1);
  const [ended, setEnded] = useState(false);
  const { run, pending, error } = useAction();

  const loadMore = useCallback(() => {
    void run(async () => {
      const page = await api<Page<T>>(`${path}?size=${SIZE}&page=${next}`);
      setOlder((rows) => [...rows, ...page.content]);
      setNext(next + 1);
      setEnded(page.last);
    });
  }, [run, path, next]);

  const rows = first.data && [...new Map([...first.data.content, ...older].map((row) => [row.id, row])).values()];
  return {
    rows,
    total: first.data?.totalElements ?? 0,
    error: first.error ?? error,
    refresh: first.refresh,
    loadMore: first.data && !first.data.last && !ended ? loadMore : null,
    pending,
  };
}
