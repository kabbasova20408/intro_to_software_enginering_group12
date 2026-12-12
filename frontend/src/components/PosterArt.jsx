import { initialOf } from '../utils/format';
import { movieTheme, seeded } from '../utils/genreTheme';

export default function PosterArt({ movie, variant = 'poster' }) {
  if (movie.posterUrl) {
    return (
      <div className={`poster-art poster-art--${variant} poster-art--image`}>
        <img src={movie.posterUrl} alt="" loading="lazy" />
      </div>
    );
  }

  const theme = movieTheme(movie);
  const random = seeded(movie.id);

  const style = {
    '--art-from': theme.from,
    '--art-to': theme.to,
    '--art-accent': theme.accent,
    '--art-angle': `${Math.round(120 + random(1) * 100)}deg`,
    '--blob-a-x': `${Math.round(random(2) * 60)}%`,
    '--blob-a-y': `${Math.round(random(3) * 50)}%`,
    '--blob-b-x': `${Math.round(40 + random(4) * 50)}%`,
    '--blob-b-y': `${Math.round(40 + random(5) * 50)}%`,
    '--ring-x': `${Math.round(55 + random(6) * 35)}%`,
    '--ring-y': `${Math.round(8 + random(7) * 40)}%`
  };

  return (
    <div className={`poster-art poster-art--${variant}`} style={style} aria-hidden="true">
      <span className="poster-art__blob poster-art__blob--a" />
      <span className="poster-art__blob poster-art__blob--b" />
      <span className="poster-art__ring" />
      <span className="poster-art__letter">{initialOf(movie.title)}</span>
      {variant === 'tall' && (
        <div className="poster-art__caption">
          <span className="poster-art__title">{movie.title}</span>
          <span className="poster-art__sub">{movie.tagline || movie.genres.join(' / ')}</span>
        </div>
      )}
    </div>
  );
}
