import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { listMovies } from '../api/movies';
import useDebounce from '../hooks/useDebounce';
import { formatScore } from '../utils/format';
import { movieTheme } from '../utils/genreTheme';
import { SearchIcon } from './Icons';

export default function SearchPill() {
  const navigate = useNavigate();
  const wrapper = useRef(null);
  const [text, setText] = useState('');
  const [open, setOpen] = useState(false);
  const [suggestions, setSuggestions] = useState([]);
  const debounced = useDebounce(text, 300);

  useEffect(() => {
    if (debounced.trim().length < 2) {
      setSuggestions([]);
      return undefined;
    }

    const controller = new AbortController();
    listMovies({ search: debounced, perPage: 5, signal: controller.signal })
      .then((result) => setSuggestions(result.items))
      .catch(() => setSuggestions([]));

    return () => controller.abort();
  }, [debounced]);

  useEffect(() => {
    const onClick = (event) => {
      if (wrapper.current && !wrapper.current.contains(event.target)) setOpen(false);
    };
    document.addEventListener('mousedown', onClick);
    return () => document.removeEventListener('mousedown', onClick);
  }, []);

  const submit = (event) => {
    event.preventDefault();
    const query = text.trim();
    navigate(query ? `/movies?search=${encodeURIComponent(query)}` : '/movies');
  };

  return (
    <section className="finder">
      <div className="container">
        <p className="finder__label">Looking for something else? Search our films:</p>
        <div className="finder__box" ref={wrapper}>
          <form className="finder__form" onSubmit={submit} role="search">
            <input
              type="search"
              value={text}
              onChange={(event) => {
                setText(event.target.value);
                setOpen(true);
              }}
              onFocus={() => setOpen(true)}
              placeholder='Try "Avatar"'
              aria-label="Search films"
              autoComplete="off"
            />
            <button type="submit" aria-label="Search">
              <SearchIcon />
            </button>
          </form>

          {open && suggestions.length > 0 && (
            <ul className="finder__list">
              {suggestions.map((movie) => {
                const theme = movieTheme(movie);
                return (
                  <li key={movie.id}>
                    <button type="button" onClick={() => navigate(`/movies/${movie.id}`)}>
                      <span
                        className="finder__swatch"
                        style={{ background: `linear-gradient(135deg, ${theme.from}, ${theme.to})` }}
                      />
                      <span className="finder__name">{movie.title}</span>
                      <span className="finder__year">{movie.year ?? ''}</span>
                      <span className="finder__score">{formatScore(movie.voteAverage)}</span>
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      </div>
    </section>
  );
}
