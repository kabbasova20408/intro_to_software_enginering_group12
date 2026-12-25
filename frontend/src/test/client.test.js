import { afterEach, describe, expect, it, vi } from 'vitest';
import { request } from '../api/client';

const respond = (status, body) =>
  vi.fn().mockResolvedValue({ ok: status < 400, status, json: () => Promise.resolve(body) });

afterEach(() => vi.unstubAllGlobals());

describe('API client', () => {
  it('leaves empty search values out of the address', async () => {
    const fetch = respond(200, { success: true });
    vi.stubGlobal('fetch', fetch);
    await request('/movies', { params: { search: ' dune ', genre: '', year: null } });
    expect(fetch.mock.calls[0][0]).toMatch(/\/movies\?search=dune$/);
  });

  it('passes on the server error', async () => {
    vi.stubGlobal('fetch', respond(403, { success: false, error: { code: 'FORBIDDEN', message: 'Not allowed' } }));
    await expect(request('/lists/1')).rejects.toMatchObject({ status: 403, code: 'FORBIDDEN', message: 'Not allowed' });
  });

  it('explains when the server cannot be reached', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('failed')));
    await expect(request('/movies')).rejects.toMatchObject({ code: 'NETWORK_ERROR' });
  });
});
