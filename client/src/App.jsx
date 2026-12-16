import { useState } from 'react';
import { BrowserRouter, Routes, Route, NavLink, Navigate } from 'react-router-dom';
import { AppContext, api } from './api.js';
import { Dashboard, Transactions, Stats, Family, Profile, Admin, AdminTransactions } from './Pages.jsx';

function Auth({ onLogin }) {
  const [reg, setReg] = useState(false);
  const [f, setF] = useState({ username: '', password: '', familyCode: '' });
  const [err, setErr] = useState('');
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  const submit = async (e) => {
    e.preventDefault(); setErr('');
    try { onLogin(await api(reg ? 'auth/register' : 'auth/login', { method: 'POST', body: f })); }
    catch (x) { setErr(x.message); }
  };
  return (
    <div className="auth-wrap">
      <div className="auth-box">
        <div className="auth-hero">
          <div className="logo">💸</div>
          <h1>Домашні фінанси</h1>
          <p>Ведіть сімейний бюджет разом: доходи, витрати, категорії та наочна статистика в одному місці.</p>
          <ul><li>📊 Графіки та аналітика</li><li>👨‍👩‍👧 Спільний облік для всієї сім'ї</li><li>🔒 Захищений вхід</li></ul>
        </div>
        <form className="auth-form" onSubmit={submit}>
          <h2>{reg ? 'Створити акаунт' : 'З поверненням!'}</h2>
          <input placeholder="Ім'я користувача" value={f.username} onChange={set('username')} required />
          <input type="password" placeholder="Пароль (від 6 символів)" value={f.password} onChange={set('password')} required />
          {reg && <input placeholder="Код сім'ї (порожньо — створити нову)" value={f.familyCode} onChange={set('familyCode')} />}
          {err && <div className="err">{err}</div>}
          <button>{reg ? 'Зареєструватися' : 'Увійти'}</button>
          <button type="button" className="link" onClick={() => setReg(!reg)}>
            {reg ? 'Вже є акаунт? Увійти' : 'Немає акаунта? Зареєструватися'}
          </button>
        </form>
      </div>
    </div>
  );
}

export default function App() {
  const [s, setS] = useState(() => JSON.parse(localStorage.getItem('session') || 'null'));
  const login = (v) => { localStorage.setItem('session', JSON.stringify(v)); setS(v); };
  const logout = () => { localStorage.removeItem('session'); setS(null); };

  if (!s) return <Auth onLogin={login} />;

  const call = async (path, opts) => {
    try { return await api(path, { ...opts, token: s.token }); }
    catch (e) { if (e.status === 401) logout(); throw e; }
  };
  const admin = s.role === 'ADMIN';
  const links = admin
    ? [['/admin', '🛡 Сім\'ї'], ['/admin/transactions', '🧾 Усі транзакції'], ['/profile', '👤 Профіль']]
    : [['/', '🏠 Головна'], ['/income', '💰 Доходи'], ['/expenses', '🧾 Витрати'], ['/stats', '📊 Статистика'], ['/family', '👨‍👩‍👧 Сім\'я'], ['/profile', '👤 Профіль']];

  return (
    <AppContext.Provider value={{ s, call, login, logout }}>
      <BrowserRouter>
        <header>
          <b className="brand">💸 Домашні фінанси</b>
          <nav>{links.map(([to, t]) => <NavLink key={to} to={to} end>{t}</NavLink>)}</nav>
          <div><span>{s.username}</span><button onClick={logout}>Вийти</button></div>
        </header>
        <main>
          <Routes>
            {admin ? (
              <>
                <Route path="/admin" element={<Admin />} />
                <Route path="/admin/transactions" element={<AdminTransactions />} />
                <Route path="/profile" element={<Profile />} />
                <Route path="*" element={<Navigate to="/admin" />} />
              </>
            ) : (
              <>
                <Route path="/" element={<Dashboard />} />
                <Route path="/income" element={<Transactions kind="income" />} />
                <Route path="/expenses" element={<Transactions kind="expenses" />} />
                <Route path="/stats" element={<Stats />} />
                <Route path="/family" element={<Family />} />
                <Route path="/profile" element={<Profile />} />
                <Route path="*" element={<Navigate to="/" />} />
              </>
            )}
          </Routes>
        </main>
      </BrowserRouter>
    </AppContext.Provider>
  );
}
