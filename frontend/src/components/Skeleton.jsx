export function CardSkeleton({ variant = 'poster' }) {
  return (
    <div className={`movie-card movie-card--${variant} is-skeleton`} aria-hidden="true">
      <div className="movie-card__art skeleton" />
      <div className="movie-card__body">
        <div className="skeleton skeleton--line" style={{ width: '45%' }} />
        <div className="skeleton skeleton--line" style={{ width: '80%', height: '1.1rem' }} />
        <div className="skeleton skeleton--line" style={{ width: '35%' }} />
      </div>
    </div>
  );
}

export function HeroSkeleton() {
  return <div className="hero hero--loading skeleton" aria-hidden="true" />;
}
