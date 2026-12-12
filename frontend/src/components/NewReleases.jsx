import { Link } from 'react-router-dom';
import MovieCard from './MovieCard';

export default function NewReleases({ movies }) {
  const [featured, ...rest] = movies;

  return (
    <section className="releases">
      <div className="container">
        <h2 className="section-title">New Releases</h2>
        <p className="section-sub">Our most recently released films.</p>

        <div className="mosaic">
          <div className="mosaic__big">
            <MovieCard movie={featured} variant="tall" index={0} />
          </div>
          {rest.map((movie, position) => (
            <div className="mosaic__small" key={movie.id}>
              <MovieCard movie={movie} variant="wide" index={position + 1} />
            </div>
          ))}
        </div>

        <div className="releases__more">
          <Link to="/movies" className="btn btn-outline-cm">
            Browse the full catalog
          </Link>
        </div>
      </div>
    </section>
  );
}
