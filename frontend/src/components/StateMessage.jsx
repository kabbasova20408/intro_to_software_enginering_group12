export default function StateMessage({ tone = 'info', title, text, actionLabel, onAction }) {
  return (
    <div className={`state-message state-message--${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <div className="state-message__orb" aria-hidden="true" />
      <h3>{title}</h3>
      {text && <p>{text}</p>}
      {actionLabel && (
        <button type="button" className="btn btn-cm" onClick={onAction}>
          {actionLabel}
        </button>
      )}
    </div>
  );
}
