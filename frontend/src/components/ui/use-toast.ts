import { useState, useCallback } from 'react';

interface ToastItem {
  id: string;
  title: string;
  description?: string;
  variant?: 'default' | 'destructive';
}

let toastListeners: ((toasts: ToastItem[]) => void)[] = [];
let toastList: ToastItem[] = [];

function notify(toast: Omit<ToastItem, 'id'>) {
  const id = Math.random().toString(36).slice(2);
  toastList = [...toastList, { ...toast, id }];
  toastListeners.forEach((l) => l(toastList));
  setTimeout(() => {
    toastList = toastList.filter((t) => t.id !== id);
    toastListeners.forEach((l) => l(toastList));
  }, 4000);
}

export function toast(opts: Omit<ToastItem, 'id'>) {
  notify(opts);
}

export function useToastState() {
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const listener = useCallback((list: ToastItem[]) => setToasts([...list]), []);

  useState(() => {
    toastListeners.push(listener);
    return () => {
      toastListeners = toastListeners.filter((l) => l !== listener);
    };
  });

  return toasts;
}
