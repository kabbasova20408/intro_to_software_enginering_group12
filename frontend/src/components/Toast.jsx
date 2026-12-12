import { useEffect } from 'react';
import { useAuth } from '../context/AuthContext';

export default function Toast() {
  const { notice, dismissNotice } = useAuth();

  useEffect(() => {
    if (!notice) return undefined;
    const timer = setTimeout(dismissNotice, 4200);
    return () => clearTimeout(timer);
  }, [notice, dismissNotice]);

  if (!notice) return null;

  return (
    <div key={notice.id} className={`toast-note toast-note--${notice.tone}`} role="status">
      <span className="toast-note__dot" />
      <span>{notice.text}</span>
      <button type="button" className="toast-note__close" onClick={dismissNotice} aria-label="Dismiss">
        &times;
      </button>
    </div>
  );
}
