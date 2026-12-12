import { request } from './client';

const RATINGS_PAGE_SIZE = 100;

export async function findMyRating(movieId, signal) {
  let page = 1;
  let seen = 0;

  while (true) {
    const payload = await request('/ratings', {
      auth: true,
      params: { page, perPage: RATINGS_PAGE_SIZE },
      signal
    });

    const match = payload.data.find((rating) => rating.movieId === Number(movieId));
    if (match) return match;

    seen += payload.data.length;
    if (payload.data.length === 0 || seen >= payload.meta.total) return null;
    page += 1;
  }
}

export async function createRating({ movieId, score, comment }) {
  const payload = await request('/ratings', {
    method: 'POST',
    auth: true,
    body: { movieId, score, comment }
  });
  return payload.data;
}

export async function updateRating(id, { movieId, score, comment }) {
  const payload = await request(`/ratings/${encodeURIComponent(id)}`, {
    method: 'PUT',
    auth: true,
    body: { movieId, score, comment }
  });
  return payload.data;
}

export async function deleteRating(id) {
  await request(`/ratings/${encodeURIComponent(id)}`, { method: 'DELETE', auth: true });
}
