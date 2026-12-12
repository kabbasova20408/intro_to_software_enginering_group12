import { request } from './client';

export async function loginRequest(email, password) {
  const payload = await request('/auth/login', {
    method: 'POST',
    body: { email: email.trim().toLowerCase(), password }
  });
  return payload.data;
}

export async function registerRequest(username, email, password) {
  const payload = await request('/auth/register', {
    method: 'POST',
    body: { username: username.trim(), email: email.trim().toLowerCase(), password }
  });
  return payload.data;
}
