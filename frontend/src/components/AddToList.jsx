import { useState } from 'react';
import { addToList, getList, getMyLists, removeFromList } from '../api/lists';
import { useAuth } from '../context/AuthContext';
import useAsync from '../hooks/useAsync';

export default function AddToList({ movieId }) {
  const { isAuthenticated, openAuth, notify } = useAuth();
  const [busy, setBusy] = useState(null);
  const { data, error, reload } = useAsync(
    async (signal) => {
      if (!isAuthenticated) return [];
      const lists = await getMyLists(signal);
      const details = await Promise.all(lists.map((list) => getList(list.id, signal)));
      return details.map(({ list, movies }) => ({ ...list, has: movies.some((movie) => movie.id === movieId) }));
    },
    [movieId, isAuthenticated]
  );

  const toggle = async (list) => {
    setBusy(list.id);
    try {
      await (list.has ? removeFromList(list.id, movieId) : addToList(list.id, movieId));
      notify(list.has ? `Removed from ${list.name}` : `Added to ${list.name}`);
      reload();
    } catch (failure) {
      notify(failure.message, 'warning');
    } finally {
      setBusy(null);
    }
  };

  return (
    <section className="add-list">
      <h3>Save this movie</h3>
      {!isAuthenticated ? (
        <button type="button" className="btn btn-cm" onClick={() => openAuth('login')}>Log in to save</button>
      ) : error ? (
        <p>Lists are not available right now.</p>
      ) : !data ? (
        <p>Loading your lists</p>
      ) : (
        <div className="add-list__chips">
          {data.map((list) => (
            <button
              type="button"
              key={list.id}
              className={`list-chip list-chip--${list.listType}`}
              aria-pressed={list.has}
              disabled={busy === list.id}
              onClick={() => toggle(list)}
            >
              {list.has ? '✓' : '+'} {list.name}
            </button>
          ))}
        </div>
      )}
    </section>
  );
}
