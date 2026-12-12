import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { listMovies } from '../api/movies';
import { GENRES, PAGE_SIZE } from '../config';
import { SearchIcon } from '../components/Icons';
import MovieCard from '../components/MovieCard';
import Pagination from '../components/Pagination';
import { CardSkeleton } from '../components/Skeleton';
import StateMessage from '../components/StateMessage';
import useAsync from '../hooks/useAsync';
import useDebounce from '../hooks/useDebounce';
import { formatNumber } from '../utils/format';
import { themeFor } from '../utils/genreTheme';

const YEAR_PATTERN = /^\d{4}$/;

export default function CatalogPage() {
  const [params, setParams] = useSearchParams();
  const search = params.get('search') ?? '';
  const genre = params.get('genre') ?? '';
  const year = params.get('year') ?? '';
  const page = Math.max(1, parseInt(params.get('page') ?? '1', 10) || 1);

  const [searchText, setSearchText] = useState(search);
  const [yearText, setYearText] = useState(year);
  const debouncedSearch = useDebounce(searchText, 400);
  const debouncedYear = useDebounce(yearText, 500);
  const pushed = useRef({ search, year });

  const update = (patch, replace = false) => {
    const next = new URLSearchParams(params);
    Object.entries(patch).forEach(([key, value]) => {
      if (value === null || value === undefined || value === '') next.delete(key);
      else next.set(key, String(value));
    });
    setParams(next, { replace });
  };

  useEffect(() => {
    if (search !== pushed.current.search) {
      pushed.current.search = search;
      setSearchText(search);
    }
    if (year !== pushed.current.year) {
      pushed.current.year = year;
      setYearText(year);
    }
  }, [search, year]);

  useEffect(() => {
    const clean = debouncedSearch.trim();
    if (clean !== search) {
      pushed.current.search = clean;
      update({ search: clean, page: null }, true);
    }
  }, [debouncedSearch]);

  useEffect(() => {
    const clean = debouncedYear.trim();
    if ((clean === '' || YEAR_PATTERN.test(clean)) && clean !== year) {
      pushed.current.year = clean;
      update({ year: clean, page: null }, true);
    }
  }, [debouncedYear]);

  const yearInvalid = yearText.trim() !== '' && !YEAR_PATTERN.test(yearText.trim());

  const { data, error, loading, reload } = useAsync(
    (signal) => listMovies({ search, genre, year, page, perPage: PAGE_SIZE, signal }),
    [search, genre, year, page]
  );

  const totalPages = data ? Math.max(1, Math.ceil(data.total / PAGE_SIZE)) : 1;

  useEffect(() => {
    if (data && data.total > 0 && page > totalPages) update({ page: null }, true);
  }, [data, page, totalPages]);

  const goToPage = (next) => {
    update({ page: next > 1 ? next : null });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const hasFilters = Boolean(search || genre || year);

  const clearFilters = () => {
    setSearchText('');
    setYearText('');
    pushed.current = { search: '', year: '' };
    setParams(new URLSearchParams());
  };

  const from = data && data.total > 0 ? (page - 1) * PAGE_SIZE + 1 : 0;
  const to = data ? Math.min(page * PAGE_SIZE, data.total) : 0;

  return (
    <div className="catalog">
      <section className="catalog__head">
        <div className="container">
          <h1 className="catalog__title">
            Browse <span>the catalog</span>
          </h1>
          <p className="catalog__lead">Search thousands of films by title, genre and year.</p>

          <div className="filters">
            <label className="filters__search">
              <SearchIcon />
              <input
                type="search"
                value={searchText}
                onChange={(event) => setSearchText(event.target.value)}
                placeholder="Search by title"
                aria-label="Search by title"
              />
            </label>
            <label className={`filters__year${yearInvalid ? ' is-invalid' : ''}`}>
              <input
                type="text"
                inputMode="numeric"
                maxLength={4}
                value={yearText}
                onChange={(event) => setYearText(event.target.value.replace(/\D/g, ''))}
                placeholder="Year"
                aria-label="Release year"
              />
            </label>
            {hasFilters && (
              <button type="button" className="btn btn-ghost" onClick={clearFilters}>
                Clear filters
              </button>
            )}
          </div>
          {yearInvalid && <p className="filters__hint">Enter a 4-digit year, for example 2009.</p>}

          <div className="chips" role="group" aria-label="Filter by genre">
            <button
              type="button"
              className={`chip${genre === '' ? ' is-active' : ''}`}
              style={{ '--from': '#ffd447', '--to': '#ff9f1c' }}
              onClick={() => update({ genre: null, page: null })}
            >
              All genres
            </button>
            {GENRES.map((name) => {
              const theme = themeFor(name);
              return (
                <button
                  key={name}
                  type="button"
                  className={`chip${genre === name ? ' is-active' : ''}`}
                  style={{ '--from': theme.from, '--to': theme.to }}
                  onClick={() => update({ genre: genre === name ? null : name, page: null })}
                  aria-pressed={genre === name}
                >
                  {name}
                </button>
              );
            })}
          </div>
        </div>
      </section>

      <section className="container catalog__body">
        {error ? (
          <StateMessage
            tone="error"
            title="We could not load the movies"
            text={error.message}
            actionLabel="Try again"
            onAction={reload}
          />
        ) : (
          <>
            <div className="catalog__count" aria-live="polite">
              {data
                ? data.total > 0
                  ? `Showing ${formatNumber(from)}-${formatNumber(to)} of ${formatNumber(data.total)} films`
                  : 'No films found'
                : 'Loading films'}
            </div>

            {data && data.total === 0 ? (
              <StateMessage
                title="No films match your search"
                text="Try a different title, another genre or remove the year."
                actionLabel="Clear filters"
                onAction={clearFilters}
              />
            ) : (
              <div className={`row row-cols-1 row-cols-sm-2 row-cols-lg-3 row-cols-xl-4 g-4 catalog__grid${loading ? ' is-loading' : ''}`}>
                {data
                  ? data.items.map((movie, position) => (
                      <div className="col" key={movie.id}>
                        <MovieCard movie={movie} variant="poster" index={position} />
                      </div>
                    ))
                  : Array.from({ length: PAGE_SIZE }, (_, position) => (
                      <div className="col" key={position}>
                        <CardSkeleton variant="poster" />
                      </div>
                    ))}
              </div>
            )}

            <Pagination page={page} totalPages={totalPages} onChange={goToPage} />
          </>
        )}
      </section>
    </div>
  );
}
