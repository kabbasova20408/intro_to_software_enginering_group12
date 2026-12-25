import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { listMovies } from '../api/movies';
import CatalogPage from '../pages/CatalogPage';

vi.mock('../api/movies');
vi.mock('../api/recommendations');

const open = (url = '/movies') => {
  listMovies.mockResolvedValue({ items: [], total: 0, page: 1, perPage: 12 });
  render(
    <MemoryRouter initialEntries={[url]}>
      <CatalogPage />
    </MemoryRouter>
  );
};

const lastQuery = () => listMovies.mock.lastCall[0];

describe('genre filter', () => {
  it('sends the chosen genre to the API', async () => {
    open();
    fireEvent.change(screen.getByLabelText('Genre'), { target: { value: 'Horror' } });
    await waitFor(() => expect(lastQuery().genre).toBe('Horror'));
  });

  it('reads the genre from the address', async () => {
    open('/movies?genre=comedy');
    expect(screen.getByLabelText('Genre').value).toBe('Comedy');
    await waitFor(() => expect(lastQuery().genre).toBe('Comedy'));
  });
});
