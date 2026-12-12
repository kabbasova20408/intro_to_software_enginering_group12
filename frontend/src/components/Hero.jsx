import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { formatDate, formatNumber, formatRuntime, toStars } from '../utils/format';
import { ClockIcon, TagIcon } from './Icons';
import PosterArt from './PosterArt';
import ScoreBadge from './ScoreBadge';
import StarRating from './StarRating';

const SLIDE_MS = 7000;

export default function Hero({ movies }) {
  const [index, setIndex] = useState(0);
  const [paused, setPaused] = useState(false);

  useEffect(() => {
    if (paused || movies.length < 2) return undefined;
    const timer = setTimeout(() => setIndex((value) => (value + 1) % movies.length), SLIDE_MS);
    return () => clearTimeout(timer);
  }, [index, paused, movies.length]);

  const movie = movies[index];
  const genre = movie.genres[0] ?? 'Unclassified';

  return (
    <header
      className="hero"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
    >
      <div className="hero__art" key={`art-${movie.id}`}>
        <PosterArt movie={movie} variant="hero" />
      </div>

      <div className="container hero__inner">
        <div className="hero__content" key={movie.id}>
          <ScoreBadge value={movie.voteAverage} size="sm" />
          <h1 className="hero__title">{movie.title}</h1>
          <div className="hero__meta">
            <StarRating value={toStars(movie.voteAverage)} size="1rem" />
            <Link to={`/movies?genre=${encodeURIComponent(genre)}`} className="hero__genre">
              <TagIcon />
              {genre}
            </Link>
            <span className="hero__date">{formatDate(movie.releaseDate)}</span>
          </div>
          <p className="hero__text">{movie.overview ?? movie.tagline ?? 'No description yet.'}</p>
          <Link to={`/movies/${movie.id}`} className="btn btn-outline-cm">
            Read more
          </Link>
        </div>

        <div className="hero__side">
          <div className="hero__chip" key={`chip-${movie.id}`}>
            <span className="hero__chip-icon">
              <ClockIcon />
            </span>
            <span>
              <strong>{formatRuntime(movie.runtime)}</strong>
              <small>{formatNumber(movie.voteCount)} votes</small>
            </span>
          </div>
          {movies.length > 1 && (
            <div className="hero__dots" role="tablist" aria-label="Featured films">
              {movies.map((item, position) => (
                <button
                  key={item.id}
                  type="button"
                  role="tab"
                  aria-selected={position === index}
                  aria-label={`Show ${item.title}`}
                  className={`hero__dot${position === index ? ' is-active' : ''}`}
                  onClick={() => setIndex(position)}
                >
                  <span style={{ animationDuration: `${SLIDE_MS}ms` }} />
                </button>
              ))}
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
