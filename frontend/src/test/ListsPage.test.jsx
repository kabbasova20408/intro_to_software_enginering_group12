import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import * as api from '../api/lists';
import ListsPage from '../pages/ListsPage';

const auth = { user: { id: 1 }, isAuthenticated: true, notify: vi.fn() };

vi.mock('../context/AuthContext', () => ({ useAuth: () => auth }));
vi.mock('../api/lists');

const open = (overrides = {}) => {
  api.getList.mockResolvedValue({
    list: { id: 5, userId: 1, name: 'Old name', isPublic: false, listType: 'CUSTOM', ...overrides },
    movies: []
  });
  api.updateList.mockResolvedValue({});
  render(
    <MemoryRouter initialEntries={['/lists/5']}>
      <Routes>
        <Route path="/lists/:id" element={<ListsPage />} />
      </Routes>
    </MemoryRouter>
  );
  return screen.findByRole('heading', { name: overrides.name ?? 'Old name' });
};

const startRenaming = async (value) => {
  await open();
  fireEvent.click(screen.getByRole('button', { name: 'Rename' }));
  fireEvent.change(screen.getByLabelText('New list name'), { target: { value } });
};

describe('list renaming', () => {
  it('saves the trimmed name and keeps the visibility', async () => {
    await startRenaming('  Weekend films  ');
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(api.updateList).toHaveBeenCalledWith(5, 'Weekend films', false));
  });

  it('does not allow an empty name', async () => {
    await startRenaming('   ');
    expect(screen.getByRole('button', { name: 'Save' }).disabled).toBe(true);
  });

  it('cancels without saving', async () => {
    await startRenaming('Something else');
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(screen.getByRole('heading', { name: 'Old name' })).toBeTruthy();
    expect(api.updateList).not.toHaveBeenCalled();
  });

  it('shows the server message when saving fails', async () => {
    await startRenaming('Taken');
    api.updateList.mockRejectedValue(new Error('Name already used'));
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(auth.notify).toHaveBeenCalledWith('Name already used', 'warning'));
  });

  it('hides editing buttons on default lists', async () => {
    await open({ name: 'Watched', listType: 'WATCHED' });
    expect(screen.queryByRole('button')).toBeNull();
  });

  it('hides editing buttons from other users', async () => {
    await open({ userId: 2 });
    expect(screen.queryByRole('button')).toBeNull();
  });
});
