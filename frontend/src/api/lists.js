import { request } from './client';

const send = async (path, options) => (await request(path, { auth: true, ...options })).data;

export const getMyLists = (signal) => send('/lists', { signal });
export const getPublicLists = (signal) => send('/lists/public', { signal });
export const getList = (id, signal) => send(`/lists/${id}`, { signal });
export const createList = (name, isPublic) => send('/lists', { method: 'POST', body: { name, isPublic } });
export const updateList = (id, name, isPublic) => send(`/lists/${id}`, { method: 'PUT', body: { name, isPublic } });
export const deleteList = (id) => send(`/lists/${id}`, { method: 'DELETE' });
export const addToList = (id, movieId) => send(`/lists/${id}/movies`, { method: 'POST', body: { movieId } });
export const removeFromList = (id, movieId) => send(`/lists/${id}/movies/${movieId}`, { method: 'DELETE' });
