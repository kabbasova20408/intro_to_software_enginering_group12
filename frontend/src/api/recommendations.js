import { request } from './client';

export const getRecommendations = async (signal) => (await request('/recommendations', { auth: true, signal })).data;
export const getSimilar = async (movieId, signal) => (await request(`/movies/${movieId}/similar`, { signal })).data;
export const searchByDescription = async (query, signal) =>
  (await request('/search/description', {
    params: { q: query },
    signal
  })).data;