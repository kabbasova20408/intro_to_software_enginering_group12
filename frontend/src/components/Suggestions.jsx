import { getRecommendations, getSimilar } from '../api/recommendations';
import { useAuth } from '../context/AuthContext';
import useAsync from '../hooks/useAsync';
import MovieCard from './MovieCard';

export default function Suggestions({ movieId }) {
  const { isAuthenticated, openAuth } = useAuth();
  const personal = !movieId;
  const locked = personal && !isAuthenticated;
  const { data, error, loading, reload } = useAsync(
    (signal) => {
      if (locked) return Promise.resolve([]);
      return personal ? getRecommendations(signal) : getSimilar(movieId, signal);
    },
    [movieId, locked]
  );

  return (
    <section className="container suggest">
      <h2 className="section-title section-title--sm">{personal ? 'Recommended for you' : 'Similar movies'}</h2>
      {locked ? (
        <div className="suggest__note">
          <p>Log in to get picks based on your ratings and lists.</p>
          <button type="button" className="btn btn-cm" onClick={() => openAuth('login')}>Log in</button>
        </div>
      ) : error ? (
        <div className="suggest__note">
          <p>Recommendations are not available right now.</p>
          <button type="button" className="btn btn-ghost" onClick={reload}>Try again</button>
        </div>
      ) : loading ? (
        <div className="suggest__note skeleton">Finding movies</div>
      ) : data.length === 0 ? (
        <div className="suggest__note">
          <p>{personal ? 'Rate or save a few movies to get recommendations.' : 'No similar movies found.'}</p>
        </div>
      ) : (
        <div className="film-grid">
          {data.slice(0, 5).map((movie, index) => (
            <div key={movie.id}>
              <MovieCard movie={movie} index={index} />
              {movie.explanation && <p className="suggest__why">{movie.explanation}</p>}
            </div>
          ))}
        </div>
      )}
    </section>
  );
}
