import { Link, useLocation, useParams } from 'react-router-dom';
import AddToList from '../components/AddToList';
import Suggestions from '../components/Suggestions';
import { getMovie } from '../api/movies';
import { ArrowLeftIcon, CalendarIcon, ClockIcon, GlobeIcon } from '../components/Icons';
import PosterArt from '../components/PosterArt';
import RatingPanel from '../components/RatingPanel';
import ScoreBadge from '../components/ScoreBadge';
import StarRating from '../components/StarRating';
import StateMessage from '../components/StateMessage';
import useAsync from '../hooks/useAsync';
import {
  formatDate,
  formatLanguage,
  formatMoney,
  formatNumber,
  formatRuntime,
  toStars
} from '../utils/format';
import { themeFor } from '../utils/genreTheme';

export default function MovieDetailPage() {
  const { id } = useParams();
  const { data, error, reload } = useAsync((signal) => getMovie(id, signal), [id]);
  const movie = data && String(data.id) === id ? data : null;
  const location = useLocation();
  const backToCatalog = location.state?.from || '/movies';

  if (error) {
    return (
      <div className="container page__center">
        <StateMessage
          tone="error"
          title={error.status === 404 ? 'We could not find that movie' : 'We could not load this movie'}
          text={error.message}
          actionLabel={error.status === 404 ? undefined : 'Try again'}
          onAction={reload}
        />
        <Link to={backToCatalog} className="detail__back detail__back--solo">
          <ArrowLeftIcon /> Back to the catalog
        </Link>
      </div>
    );
  }

  if (!movie) {
    return (
      <div className="detail">
        <div className="detail__banner skeleton" />
        <div className="container detail__layout">
          <div className="skeleton skeleton--line" style={{ height: '12rem' }} />
          <div className="skeleton skeleton--line" style={{ height: '18rem' }} />
        </div>
      </div>
    );
  }

  const facts = [
    ['Original title', movie.originalTitle ?? movie.title],
    ['Language', formatLanguage(movie.originalLanguage)],
    ['Status', movie.status ?? 'Unknown'],
    ['Votes', formatNumber(movie.voteCount)],
    ['Popularity', movie.popularity ? movie.popularity.toFixed(1) : 'Unknown'],
    ['Budget', formatMoney(movie.budget)],
    ['Revenue', formatMoney(movie.revenue)]
  ];

  return (
    <article className="detail">
      <header className="detail__banner">
        <div className="detail__banner-bg">
          <PosterArt movie={movie} variant="banner" />
        </div>
        <div className="container detail__banner-inner">
          <Link to={backToCatalog} className="detail__back">
            <ArrowLeftIcon /> Back to catalog
          </Link>
          <div className="detail__headline">
            <ScoreBadge value={movie.voteAverage} size="lg" />
            <h1>{movie.title}</h1>
            {movie.tagline && <p className="detail__tagline">{movie.tagline}</p>}
            <div className="detail__meta">
              <StarRating value={toStars(movie.voteAverage)} size="1.1rem" />
              <span className="detail__meta-item">
                <CalendarIcon /> {formatDate(movie.releaseDate)}
              </span>
              <span className="detail__meta-item">
                <ClockIcon /> {formatRuntime(movie.runtime)}
              </span>
            </div>
          </div>
        </div>
      </header>

      <div className="container detail__layout">
        <div className="detail__main">
          {movie.genres.length > 0 && (
            <div className="detail__genres">
              {movie.genres.map((genre) => {
                const theme = themeFor(genre);
                return (
                  <Link
                    key={genre}
                    to={`/movies?genre=${encodeURIComponent(genre)}`}
                    className="genre-pill"
                    style={{ '--from': theme.from, '--to': theme.to }}
                  >
                    {genre}
                  </Link>
                );
              })}
            </div>
          )}

          <h2 className="detail__heading">Overview</h2>
          <p className="detail__overview">{movie.overview ?? 'No description is available for this movie yet.'}</p>

          {movie.keywords.length > 0 && (
            <>
              <h2 className="detail__heading">Keywords</h2>
              <ul className="keywords">
                {movie.keywords.map((keyword) => (
                  <li key={keyword}>{keyword}</li>
                ))}
              </ul>
            </>
          )}
        </div>

        <aside className="detail__side">
          <AddToList movieId={movie.id} />
          <RatingPanel movie={movie} />

          <section className="facts">
            <h3>Details</h3>
            <dl>
              {facts.map(([label, value]) => (
                <div key={label}>
                  <dt>{label}</dt>
                  <dd>{value}</dd>
                </div>
              ))}
            </dl>
            {movie.homepage && (
              <a className="facts__link" href={movie.homepage} target="_blank" rel="noreferrer">
                <GlobeIcon /> Official website
              </a>
            )}
          </section>
        </aside>
      </div>
      <Suggestions movieId={movie.id} />
    </article>
  );
}
