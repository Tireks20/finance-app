import { createContext, useContext } from 'react';

export const AppContext = createContext(null);
export const useApp = () => useContext(AppContext);

export const money = (n) => Number(n || 0).toLocaleString('uk-UA', { style: 'currency', currency: 'UAH' });
export const COLORS = ['#10b981', '#ef4444', '#6366f1', '#f59e0b', '#8b5cf6', '#06b6d4', '#f97316', '#64748b'];
export const CATEGORIES = {
  income: ['Зарплата', 'Підробіток', 'Подарунок', 'Інше'],
  expenses: ['Їжа', 'Транспорт', 'Комунальні', 'Розваги', 'Здоров\'я', 'Одяг', 'Інше'],
};

/** Запит до REST API. params - query-параметри (порожні значення відкидаються). */
export async function api(path, { method = 'GET', body, token, params } = {}) {
  const clean = params ? Object.entries(params).filter(([, v]) => v !== '' && v != null) : [];
  const qs = clean.length ? '?' + new URLSearchParams(clean) : '';
  const res = await fetch(`/api/${path}${qs}`, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  if (!res.ok) {
    let msg = res.statusText;
    try { msg = (await res.json()).message || msg; } catch { /* порожня відповідь */ }
    const err = new Error(res.status === 401 && token ? 'Сесія завершилась, увійдіть знову' : msg || `Помилка ${res.status}`);
    err.status = res.status;
    throw err;
  }
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}
