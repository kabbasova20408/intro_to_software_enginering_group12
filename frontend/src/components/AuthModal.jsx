import { useEffect, useState } from 'react';
import { Modal } from 'react-bootstrap';
import { useAuth } from '../context/AuthContext';
import { EyeIcon, EyeOffIcon, LogoIcon } from './Icons';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const EMPTY = { username: '', email: '', password: '' };

function validate(mode, values) {
  const errors = {};

  if (mode === 'register') {
    const name = values.username.trim();
    if (name.length < 3 || name.length > 50) {
      errors.username = 'Username must contain between 3 and 50 characters.';
    }
  }

  if (!EMAIL_PATTERN.test(values.email.trim())) {
    errors.email = 'Please enter a valid email address.';
  }

  if (mode === 'register') {
    if (values.password.length < 8 || values.password.length > 72) {
      errors.password = 'Password must contain between 8 and 72 characters.';
    }
  } else if (!values.password) {
    errors.password = 'Please enter your password.';
  }

  return errors;
}

export default function AuthModal() {
  const { modalMode, openAuth, closeAuth, login, register } = useAuth();
  const [values, setValues] = useState(EMPTY);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState('');
  const [busy, setBusy] = useState(false);
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    setValues(EMPTY);
    setErrors({});
    setServerError('');
    setVisible(false);
  }, [modalMode]);

  if (!modalMode) return null;

  const isRegister = modalMode === 'register';

  const change = (field) => (event) => {
    setValues((previous) => ({ ...previous, [field]: event.target.value }));
    setErrors((previous) => ({ ...previous, [field]: undefined }));
    setServerError('');
  };

  const submit = async (event) => {
    event.preventDefault();
    const found = validate(modalMode, values);
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    setServerError('');
    try {
      if (isRegister) {
        await register(values.username, values.email, values.password);
      } else {
        await login(values.email, values.password);
      }
      closeAuth();
    } catch (error) {
      setServerError(error.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal show centered size="lg" onHide={closeAuth} className="auth-modal" contentClassName="auth-card">
      <div className="auth-grid">
        <aside className="auth-aside">
          <span className="auth-aside__blob auth-aside__blob--a" />
          <span className="auth-aside__blob auth-aside__blob--b" />
          <LogoIcon className="auth-aside__logo" />
          <h2>{isRegister ? 'Join the movie club' : 'Welcome back'}</h2>
          <p>
            {isRegister
              ? 'Create an account to rate films and keep your opinions in one place.'
              : 'Log in to rate films and see the scores you gave.'}
          </p>
          <ul>
            <li>Rate any movie from 1 to 5</li>
            <li>Add a short comment</li>
            <li>Change your mind anytime</li>
          </ul>
        </aside>

        <form className="auth-form" onSubmit={submit} noValidate>
          <button type="button" className="auth-close" onClick={closeAuth} aria-label="Close">
            &times;
          </button>
          <h3>{isRegister ? 'Create your account' : 'Log in'}</h3>

          {serverError && (
            <div className="auth-alert" role="alert">
              {serverError}
            </div>
          )}

          {isRegister && (
            <div className="field">
              <label htmlFor="auth-username">Username</label>
              <input
                id="auth-username"
                type="text"
                autoComplete="username"
                value={values.username}
                onChange={change('username')}
                className={errors.username ? 'is-invalid' : ''}
                placeholder="moviefan"
              />
              {errors.username && <span className="field__error">{errors.username}</span>}
            </div>
          )}

          <div className="field">
            <label htmlFor="auth-email">Email</label>
            <input
              id="auth-email"
              type="email"
              autoComplete="email"
              value={values.email}
              onChange={change('email')}
              className={errors.email ? 'is-invalid' : ''}
              placeholder="you@example.com"
            />
            {errors.email && <span className="field__error">{errors.email}</span>}
          </div>

          <div className="field">
            <label htmlFor="auth-password">Password</label>
            <div className="field__wrap">
              <input
                id="auth-password"
                type={visible ? 'text' : 'password'}
                autoComplete={isRegister ? 'new-password' : 'current-password'}
                value={values.password}
                onChange={change('password')}
                className={errors.password ? 'is-invalid' : ''}
                placeholder={isRegister ? 'At least 8 characters' : 'Your password'}
              />
              <button
                type="button"
                className="field__toggle"
                onClick={() => setVisible((value) => !value)}
                aria-label={visible ? 'Hide password' : 'Show password'}
              >
                {visible ? <EyeOffIcon /> : <EyeIcon />}
              </button>
            </div>
            {errors.password && <span className="field__error">{errors.password}</span>}
          </div>

          <button type="submit" className="btn btn-cm btn-cm--block" disabled={busy}>
            {busy ? 'Please wait...' : isRegister ? 'Create account' : 'Log in'}
          </button>

          <p className="auth-switch">
            {isRegister ? 'Already have an account?' : 'New to CineMatch?'}{' '}
            <button type="button" onClick={() => openAuth(isRegister ? 'login' : 'register')}>
              {isRegister ? 'Log in' : 'Create an account'}
            </button>
          </p>
        </form>
      </div>
    </Modal>
  );
}
