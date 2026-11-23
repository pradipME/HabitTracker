import { useCallback, useEffect, useRef, useSyncExternalStore } from 'react';

/**
 * Minimal modal stack. Only the topmost dialog traps focus and handles Escape, and body
 * scrolling stays locked until every dialog has closed. This keeps nested flows such as
 * "manage categories → edit category" accessible.
 */
const openModalIds: string[] = [];
const listeners = new Set<() => void>();

function syncScrollLock(): void {
  if (typeof document === 'undefined') return;
  document.body.style.overflow = openModalIds.length > 0 ? 'hidden' : '';
}

function notify(): void {
  syncScrollLock();
  for (const listener of listeners) listener();
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useIsTopModal(id: string, open: boolean): boolean {
  const idRef = useRef(id);
  idRef.current = id;

  const subscribeCallback = useCallback((listener: () => void) => subscribe(listener), []);
  const getSnapshot = useCallback(
    () => openModalIds[openModalIds.length - 1] === idRef.current,
    [],
  );
  const isTop = useSyncExternalStore(subscribeCallback, getSnapshot, () => false);

  useEffect(() => {
    if (!open) return;
    if (!openModalIds.includes(id)) openModalIds.push(id);
    notify();
    return () => {
      const index = openModalIds.indexOf(id);
      if (index >= 0) openModalIds.splice(index, 1);
      notify();
    };
  }, [id, open]);

  return open && isTop;
}

export function hasOtherOpenModals(): boolean {
  return openModalIds.length > 0;
}
