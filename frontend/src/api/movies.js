import { NEW_RELEASE_YEARS } from '../config';
import { request } from './client';

export async function listMovies({ search, genre, year, page = 1, perPage = 12, signal } = {}) {
  const payload = await request('/movies', {
    params: { search, genre, year, page, perPage },
    signal
  });

  return {
    items: payload.data,
    total: payload.meta.total,
    page: payload.meta.page,
    perPage: payload.meta.perPage
  };
}

export async function getMovie(id, signal) {
  const payload = await request(`/movies/${encodeURIComponent(id)}`, { signal });
  return payload.data;
}

export async function getNewReleases(signal) {
  const results = await Promise.all(
    NEW_RELEASE_YEARS.map((year) => listMovies({ year, perPage: 100, signal }))
  );

  return results
    .flatMap((result) => result.items)
    .filter((movie) => movie.releaseDate)
    .sort((a, b) => b.releaseDate.localeCompare(a.releaseDate));
}
