import { Link, useLocation } from 'react-router-dom';
import { toStars } from '../utils/format';
import { ArrowRightIcon, TagIcon } from './Icons';
import PosterArt from './PosterArt';
import ScoreBadge from './ScoreBadge';
import StarRating from './StarRating';

export default function MovieCard({ movie, variant = 'poster', index = 0 }) {
  const genre = movie.genres[0] ?? 'Unclassified';
  const location = useLocation();
  const returnTo = location.pathname + location.search;

  return (
    <Link
      to={`/movies/${movie.id}`}
      state={{ from: returnTo }}
      className={`movie-card movie-card--${variant}`}
      style={{ '--i': index }}
    >
      <div className="movie-card__art">
        <PosterArt movie={movie} variant={variant} />
        <ScoreBadge value={movie.voteAverage} />
        <span className="movie-card__hover">
          View details
          <ArrowRightIcon />
        </span>
      </div>
      <div className="movie-card__body">
        <div className="movie-card__row">
          <StarRating value={toStars(movie.voteAverage)} size="0.85rem" />
          {movie.year && <span className="movie-card__year">{movie.year}</span>}
        </div>
        <h3 className="movie-card__title">{movie.title}</h3>
        <span className="movie-card__tag">
          <TagIcon />
          {genre}
        </span>
      </div>
    </Link>
  );
}
