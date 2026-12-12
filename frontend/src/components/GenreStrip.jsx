import { Link } from 'react-router-dom';
import { GENRES } from '../config';
import { themeFor } from '../utils/genreTheme';

export default function GenreStrip() {
  return (
    <section className="genres">
      <div className="container">
        <h2 className="section-title section-title--sm">Browse by genre</h2>
        <div className="genres__cloud">
          {GENRES.map((genre, index) => {
            const theme = themeFor(genre);
            return (
              <Link
                key={genre}
                to={`/movies?genre=${encodeURIComponent(genre)}`}
                className="genre-pill"
                style={{ '--from': theme.from, '--to': theme.to, '--i': index }}
              >
                {genre}
              </Link>
            );
          })}
        </div>
      </div>
    </section>
  );
}
