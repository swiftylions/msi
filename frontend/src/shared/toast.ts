export type ToastMessage = { id: number; message: string };

type Listener = (toast: ToastMessage) => void;

const listeners = new Set<Listener>();
let nextId = 1;

export function showToast(message: string) {
  const toast = { id: nextId++, message };
  listeners.forEach((listener) => listener(toast));
}

export function subscribeToasts(listener: Listener) {
  listeners.add(listener);
  return () => { listeners.delete(listener) }
}
