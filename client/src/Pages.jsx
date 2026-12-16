import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import Chart from './Chart.jsx';
import { useApp, money, COLORS, CATEGORIES } from './api.js';

/** Завантаження даних із сервера: повертає [дані, помилка, перезавантажити]. */
function useLoad(fn, deps) {
  const [data, setData] = useState(null);
  const [err, setErr] = useState('');
  const reload = () => fn().then((d) => { setData(d); setErr(''); }).catch((e) => setErr(e.message));
  useEffect(() => { reload(); }, deps);
  return [data, err, reload];
}
const Err = ({ err }) => (err ? <div className="card err">{err}</div> : null);
const fmt = (d) => new Date(d).toLocaleString('uk-UA');
const byDate = (a, b) => b.date.localeCompare(a.date);

const pie = (obj) => ({
  labels: Object.keys(obj),
  datasets: [{ data: Object.values(obj), backgroundColor: COLORS }],
});
const monthlyData = (m) => ({
  labels: Object.keys(m),
  datasets: [
    { label: 'Доходи', data: Object.values(m).map((v) => v[0]), backgroundColor: '#10b981' },
    { label: 'Витрати', data: Object.values(m).map((v) => v[1]), backgroundColor: '#ef4444' },
  ],
});

// ---------------- Головна ----------------
export function Dashboard() {
  const { call } = useApp();
  const [d, err] = useLoad(async () => {
    const [bal, st, inc, exp] = await Promise.all([call('balance'), call('stats'), call('income'), call('expenses')]);
    const recent = [...inc.map((t) => ({ ...t, kind: 'income' })), ...exp.map((t) => ({ ...t, kind: 'expenses' }))]
      .sort(byDate).slice(0, 6);
    return { bal, st, recent };
  }, []);
  if (!d) return <Err err={err} />;
  const { bal, st, recent } = d;
  return (
    <>
      <div className="cards">
        <div className="stat s-in"><span>💰 Доходи</span><div className="big">{money(bal.income)}</div></div>
        <div className="stat s-out"><span>🧾 Витрати</span><div className="big">{money(bal.expenses)}</div></div>
        <div className="stat s-bal"><span>⚖️ Баланс</span><div className="big">{money(bal.balance)}</div></div>
      </div>
      <div className="grid2">
        <div className="card"><h3>Доходи і витрати</h3>
          <Chart type="doughnut" data={{ labels: ['Доходи', 'Витрати'], datasets: [{ data: [bal.income, bal.expenses], backgroundColor: ['#10b981', '#ef4444'] }] }} />
        </div>
        <div className="card"><h3>По місяцях</h3><Chart type="bar" data={monthlyData(st.monthly)} /></div>
      </div>
      <div className="card"><h3>Останні транзакції</h3>
        <table><tbody>
          {recent.map((t) => (
            <tr key={t.kind + t.id}><td>{fmt(t.date)}</td><td>{t.memberName}</td><td>{t.category}</td><td>{t.description}</td>
              <td className={t.kind === 'income' ? 'in' : 'out'}>{t.kind === 'income' ? '+' : '−'}{money(t.amount)}</td></tr>
          ))}
          {!recent.length && <tr><td>Транзакцій ще немає — додайте першу у розділі «Доходи» або «Витрати»</td></tr>}
        </tbody></table>
      </div>
    </>
  );
}

// ---------------- Доходи / Витрати ----------------
export function Transactions({ kind }) {
  const { call } = useApp();
  const isIn = kind === 'income';
  const cats = CATEGORIES[kind];
  const [f, setF] = useState({ from: '', to: '', memberId: '', category: '' });
  const [form, setForm] = useState({ memberId: '', amount: '', category: cats[0], description: '', date: '' });
  const [msg, setMsg] = useState('');
  const [members] = useLoad(() => call('members'), []);
  const [rows, err, reload] = useLoad(() => call(kind, { params: f }), [kind, f.from, f.to, f.memberId, f.category]);
  useEffect(() => { setForm((x) => ({ ...x, category: cats[0] })); setF((x) => ({ ...x, category: '' })); }, [kind]);

  const submit = async (e) => {
    e.preventDefault(); setMsg('');
    try {
      await call(kind, { method: 'POST', body: {
        memberId: Number(form.memberId || members?.[0]?.id), amount: Number(form.amount),
        category: form.category, description: form.description, date: form.date || null } });
      setForm({ ...form, amount: '', description: '' }); reload();
    } catch (x) { setMsg(x.message); }
  };
  const del = async (id) => { try { await call(`${kind}/${id}`, { method: 'DELETE' }); reload(); } catch (x) { setMsg(x.message); } };
  const total = (rows || []).reduce((s, t) => s + t.amount, 0);

  return (
    <>
      <h2>{isIn ? 'Доходи' : 'Витрати'}</h2>
      <Err err={err || msg} />
      <form className="card row" onSubmit={submit}>
        <select value={form.memberId || members?.[0]?.id || ''} onChange={(e) => setForm({ ...form, memberId: e.target.value })}>
          {(members || []).map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
        </select>
        <input type="number" min="0.01" step="0.01" placeholder="Сума" value={form.amount} onChange={(e) => setForm({ ...form, amount: e.target.value })} required />
        <select value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })}>
          {cats.map((c) => <option key={c}>{c}</option>)}
        </select>
        <input placeholder="Опис" value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        <input type="datetime-local" value={form.date} onChange={(e) => setForm({ ...form, date: e.target.value })} />
        <button>{isIn ? 'Додати дохід' : 'Додати витрату'}</button>
      </form>
      <div className="card row">
        <b>Фільтри:</b>
        <input type="date" value={f.from} onChange={(e) => setF({ ...f, from: e.target.value })} />
        <input type="date" value={f.to} onChange={(e) => setF({ ...f, to: e.target.value })} />
        <select value={f.memberId} onChange={(e) => setF({ ...f, memberId: e.target.value })}>
          <option value="">Усі члени сім'ї</option>{(members || []).map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
        </select>
        <select value={f.category} onChange={(e) => setF({ ...f, category: e.target.value })}>
          <option value="">Усі категорії</option>{cats.map((c) => <option key={c}>{c}</option>)}
        </select>
        <button className="link" onClick={() => setF({ from: '', to: '', memberId: '', category: '' })}>Скинути</button>
      </div>
      <div className="card">
        <table>
          <thead><tr><th>Дата</th><th>Хто</th><th>Категорія</th><th>Опис</th><th>Сума</th><th /></tr></thead>
          <tbody>
            {(rows || []).map((t) => (
              <tr key={t.id}><td>{fmt(t.date)}</td><td>{t.memberName}</td><td>{t.category}</td><td>{t.description}</td>
                <td className={isIn ? 'in' : 'out'}>{money(t.amount)}</td><td><button className="del" onClick={() => del(t.id)}>✕</button></td></tr>
            ))}
            {rows && !rows.length && <tr><td colSpan="6">Записів немає</td></tr>}
          </tbody>
          <tfoot><tr><th colSpan="4">Разом</th><th>{money(total)}</th><th /></tr></tfoot>
        </table>
      </div>
    </>
  );
}

// ---------------- Статистика ----------------
export function Stats() {
  const { call } = useApp();
  const [p, setP] = useState({ from: '', to: '' });
  const [st, err] = useLoad(() => call('stats', { params: p }), [p.from, p.to]);
  return (
    <>
      <h2>Фінансова статистика</h2>
      <div className="card row"><b>Період:</b>
        <input type="date" value={p.from} onChange={(e) => setP({ ...p, from: e.target.value })} />
        <input type="date" value={p.to} onChange={(e) => setP({ ...p, to: e.target.value })} />
        <button className="link" onClick={() => setP({ from: '', to: '' })}>Скинути</button>
      </div>
      <Err err={err} />
      {st && (
        <div className="grid2">
          <div className="card"><h3>Витрати за категоріями</h3><Chart type="doughnut" data={pie(st.expensesByCategory)} /></div>
          <div className="card"><h3>Доходи за категоріями</h3><Chart type="doughnut" data={pie(st.incomeByCategory)} /></div>
          <div className="card"><h3>По членах сім'ї</h3>
            <Chart type="bar" data={{ labels: Object.keys(st.byMember), datasets: [
              { label: 'Доходи', data: Object.values(st.byMember).map((v) => v[0]), backgroundColor: '#10b981' },
              { label: 'Витрати', data: Object.values(st.byMember).map((v) => v[1]), backgroundColor: '#ef4444' }] }} /></div>
          <div className="card"><h3>Динаміка по місяцях</h3><Chart type="line" data={{ labels: Object.keys(st.monthly), datasets: [
            { label: 'Доходи', data: Object.values(st.monthly).map((v) => v[0]), borderColor: '#10b981' },
            { label: 'Витрати', data: Object.values(st.monthly).map((v) => v[1]), borderColor: '#ef4444' }] }} /></div>
        </div>
      )}
    </>
  );
}

// ---------------- Сім'я ----------------
export function Family() {
  const { s, call } = useApp();
  const [members, err, reload] = useLoad(() => call('members'), []);
  const empty = { name: '', role: '', color: '#6366f1', login: '', password: '' };
  const [nm, setNm] = useState(empty);
  const [show, setShow] = useState(false);
  const [msg, setMsg] = useState('');
  const [ok, setOk] = useState('');
  const set = (k) => (e) => setNm({ ...nm, [k]: e.target.value });
  const run = async (fn, okText = '') => {
    try { setMsg(''); setOk(''); await fn(); setOk(okText); reload(); } catch (x) { setMsg(x.message); }
  };
  const setPassword = (m) => {
    const login = m.username ? null : prompt('Логін для входу (порожньо — ім\'я)', m.name);
    if (!m.username && login === null) return;
    const password = prompt(m.username ? `Новий пароль для «${m.username}» (від 6 символів)` : 'Пароль (від 6 символів)');
    if (password) run(() => call(`members/${m.id}`, { method: 'PUT', body: { login, username: login, password } }), 'Пароль збережено');
  };
  return (
    <>
      <h2>Сім'я</h2>
      <Err err={err || msg} />
      {ok && <div className="card ok">{ok}</div>}
      <div className="card">Код сім'ї для приєднання нових користувачів: <span className="pill">{s.familyCode}</span></div>
      <div className="card">
        <table>
          <thead><tr><th /><th>Ім'я</th><th>Роль</th><th>Логін</th><th /></tr></thead>
          <tbody>
            {(members || []).map((m) => (
              <tr key={m.id}>
                <td><span className="dot" style={{ background: m.color || '#999' }} /></td><td>{m.name}</td><td>{m.role}</td>
                <td>{m.username ? <span className="pill">🔑 {m.username}</span> : <span className="muted">без акаунта</span>}</td>
                <td className="row">
                  <button className="link" onClick={() => { const n = prompt('Нове ім\'я', m.name); if (n) run(() => call(`members/${m.id}`, { method: 'PUT', body: { name: n } })); }}>Перейменувати</button>
                  <button className="link" onClick={() => setPassword(m)}>{m.username ? 'Змінити пароль' : 'Створити акаунт'}</button>
                  <button className="del" onClick={() => { if (confirm('Видалити члена сім\'ї разом з його транзакціями та акаунтом?')) run(() => call(`members/${m.id}`, { method: 'DELETE' })); }}>Видалити</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <form className="card form" onSubmit={(e) => { e.preventDefault(); run(async () => { await call('members', { method: 'POST', body: { name: nm.name, role: nm.role, color: nm.color, username: nm.login, password: nm.password } }); setNm(empty); }, 'Члена сім\'ї додано'); }}>
        <h3>Додати члена сім'ї</h3>
        <div className="row">
          <input placeholder="Ім'я" value={nm.name} onChange={set('name')} required />
          <input placeholder="Роль (мати, син…)" value={nm.role} onChange={set('role')} />
          <input type="color" title="Колір" value={nm.color} onChange={set('color')} />
        </div>
        <div className="hint">Щоб людина могла входити у свій акаунт, задайте логін і власний пароль (від 6 символів). Без пароля це лише запис для обліку.</div>
        <div className="row">
          <input placeholder="Логін (порожньо — ім'я)" value={nm.login} onChange={set('login')} autoComplete="off" />
          <input type={show ? 'text' : 'password'} placeholder="Пароль" value={nm.password} onChange={set('password')} autoComplete="new-password" />
          <button type="button" className="ghost" onClick={() => setShow(!show)}>{show ? '🙈 Сховати' : '👁 Показати'}</button>
          <button>Додати</button>
        </div>
      </form>
    </>
  );
}

// ---------------- Профіль ----------------
export function Profile() {
  const { s, call, login } = useApp();
  const [f, setF] = useState({ username: s.username, password: '' });
  const [msg, setMsg] = useState({ ok: '', err: '' });
  const submit = async (e) => {
    e.preventDefault();
    try {
      login(await call('profile', { method: 'PUT', body: f }));
      setF({ ...f, password: '' }); setMsg({ ok: 'Дані збережено', err: '' });
    } catch (x) { setMsg({ ok: '', err: x.message }); }
  };
  return (
    <form className="card auth" onSubmit={submit}>
      <h2>Профіль</h2>
      <label>Ім'я користувача<input value={f.username} onChange={(e) => setF({ ...f, username: e.target.value })} required /></label>
      <label>Новий пароль (залиште порожнім, щоб не змінювати)
        <input type="password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} /></label>
      {msg.err && <div className="err">{msg.err}</div>}{msg.ok && <div className="in">{msg.ok}</div>}
      <button>Зберегти</button>
    </form>
  );
}

// ---------------- Адмін-панель: сім'ї ----------------
export function Admin() {
  const { call } = useApp();
  const nav = useNavigate();
  const [list, err, reload] = useLoad(() => call('admin/families'), []);
  const [msg, setMsg] = useState('');
  const run = async (fn) => { try { setMsg(''); await fn(); } catch (x) { setMsg(x.message); } };
  return (
    <>
      <h2>Адміністративна панель</h2>
      <Err err={err || msg} />
      <div className="card">
        <h3>Сім'ї</h3>
        <table>
          <thead><tr><th>ID</th><th>Код</th><th>Створено</th><th>Члени</th><th>Користувачі</th><th /></tr></thead>
          <tbody>
            {(list || []).map((f) => (
              <tr key={f.id}>
                <td>{f.id}</td><td><span className="pill">{f.code}</span></td><td>{fmt(f.createdAt)}</td><td>{f.members}</td><td>{f.users}</td>
                <td className="row">
                  <button className="link" onClick={() => nav(`/admin/transactions?family=${f.id}`)}>Транзакції</button>
                  <button className="del" onClick={() => { if (confirm('Видалити сім\'ю з усіма даними?')) run(async () => { await call(`admin/families/${f.id}`, { method: 'DELETE' }); reload(); }); }}>Видалити</button>
                </td>
              </tr>
            ))}
            {list && !list.length && <tr><td colSpan="6">Сімей ще немає</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  );
}

// ---------------- Адмін-панель: усі транзакції (редагування) ----------------
export function AdminTransactions() {
  const { call } = useApp();
  const [sp, setSp] = useSearchParams();
  const familyId = sp.get('family') || '';
  const [rows, err, reload] = useLoad(() => call('admin/transactions'), []);
  const [fams] = useLoad(() => call('admin/families'), []);
  const [kind, setKind] = useState('');
  const [q, setQ] = useState('');
  const [edit, setEdit] = useState(null);
  const [msg, setMsg] = useState('');
  const shown = (rows || []).filter((t) => (!familyId || String(t.familyId) === familyId) && (!kind || t.kind === kind)
    && (!q || `${t.member} ${t.description} ${t.category}`.toLowerCase().includes(q.toLowerCase())));
  const run = async (fn) => { try { setMsg(''); await fn(); reload(); } catch (x) { setMsg(x.message); } };
  const save = (e) => {
    e.preventDefault();
    run(async () => {
      await call(`admin/tx/${edit.kind}/${edit.id}`, { method: 'PUT', body: {
        amount: Number(edit.amount), category: edit.category, description: edit.description, date: edit.date || null } });
      setEdit(null);
    });
  };
  return (
    <>
      <h2>Усі транзакції</h2>
      <Err err={err || msg} />
      <div className="card row">
        <select value={familyId} onChange={(e) => setSp(e.target.value ? { family: e.target.value } : {})}>
          <option value="">Усі сім'ї</option>{(fams || []).map((f) => <option key={f.id} value={f.id}>{f.code}</option>)}
        </select>
        <select value={kind} onChange={(e) => setKind(e.target.value)}>
          <option value="">Доходи і витрати</option><option value="income">Лише доходи</option><option value="expenses">Лише витрати</option>
        </select>
        <input placeholder="🔍 Пошук: хто, категорія, опис" value={q} onChange={(e) => setQ(e.target.value)} />
        <span className="muted">Знайдено: {shown.length}</span>
      </div>
      <div className="card">
        <table>
          <thead><tr><th>Дата</th><th>Сім'я</th><th>Тип</th><th>Хто</th><th>Категорія</th><th>Опис</th><th>Сума</th><th /></tr></thead>
          <tbody>
            {shown.map((t) => (
              <tr key={t.kind + t.id}>
                <td>{fmt(t.date)}</td><td><span className="pill">{t.family}</span></td>
                <td>{t.kind === 'income' ? 'Дохід' : 'Витрата'}</td><td>{t.member}</td><td>{t.category}</td><td>{t.description}</td>
                <td className={t.kind === 'income' ? 'in' : 'out'}>{money(t.amount)}</td>
                <td className="row">
                  <button className="link" onClick={() => setEdit({ ...t, date: String(t.date).slice(0, 16) })}>✏️ Редагувати</button>
                  <button className="del" onClick={() => { if (confirm('Видалити транзакцію?')) run(() => call(`admin/tx/${t.kind}/${t.id}`, { method: 'DELETE' })); }}>✕</button>
                </td>
              </tr>
            ))}
            {rows && !shown.length && <tr><td colSpan="8">Транзакцій немає</td></tr>}
          </tbody>
        </table>
      </div>
      {edit && (
        <div className="modal-bg" onClick={() => setEdit(null)}>
          <form className="card modal" onClick={(e) => e.stopPropagation()} onSubmit={save}>
            <h3>Редагування: {edit.kind === 'income' ? 'дохід' : 'витрата'} ({edit.member})</h3>
            <label>Сума<input type="number" min="0.01" step="0.01" value={edit.amount} onChange={(e) => setEdit({ ...edit, amount: e.target.value })} required /></label>
            <label>Категорія
              <select value={edit.category} onChange={(e) => setEdit({ ...edit, category: e.target.value })}>
                {[...new Set([...CATEGORIES[edit.kind], edit.category].filter(Boolean))].map((c) => <option key={c}>{c}</option>)}
              </select>
            </label>
            <label>Опис<input value={edit.description} onChange={(e) => setEdit({ ...edit, description: e.target.value })} /></label>
            <label>Дата й час<input type="datetime-local" value={edit.date} onChange={(e) => setEdit({ ...edit, date: e.target.value })} /></label>
            <div className="row"><button>Зберегти</button><button type="button" className="ghost" onClick={() => setEdit(null)}>Скасувати</button></div>
          </form>
        </div>
      )}
    </>
  );
}
