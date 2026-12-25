import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import * as api from '../api/lists';
import MovieCard from '../components/MovieCard';
import StateMessage from '../components/StateMessage';
import { useAuth } from '../context/AuthContext';
import useAsync from '../hooks/useAsync';

function Problem({ error, onRetry }) {
  return <StateMessage tone="error" title="Lists could not be loaded" text={error.message} actionLabel="Try again" onAction={onRetry} />;
}

function ListView({ id }) {
  const { user, notify } = useAuth();
  const navigate = useNavigate();
  const { data, error, reload } = useAsync((signal) => api.getList(id, signal), [id, user?.id]);
  const [newName, setNewName] = useState(null);

  if (error) return <Problem error={error} onRetry={reload} />;
  if (!data || String(data.list.id) !== id) return <p>Loading list</p>;

  const { list, movies } = data;
  const owner = user?.id === list.userId;
  const editable = owner && list.listType === 'CUSTOM';
  const renaming = editable && newName !== null;

  const run = async (action, after = reload) => {
    try {
      await action();
      after();
    } catch (failure) {
      notify(failure.message, 'warning');
    }
  };

  const rename = (event) => {
    event.preventDefault();
    const trimmed = newName.trim();
    if (!trimmed) return;
    if (trimmed === list.name) {
      setNewName(null);
      return;
    }
    run(
      () => api.updateList(list.id, trimmed, list.isPublic),
      () => {
        setNewName(null);
        reload();
      }
    );
  };

  return (
    <>
      <Link to="/lists" className="list-back">Back to lists</Link>
      <header className={`list-head list-card--${list.listType}`}>
        {renaming ? (
          <form className="list-form list-rename" onSubmit={rename}>
            <input value={newName} maxLength={100} onChange={(event) => setNewName(event.target.value)} aria-label="New list name" autoFocus />
            <button type="submit" className="btn btn-cm" disabled={!newName.trim()}>Save</button>
            <button type="button" className="btn btn-ghost" onClick={() => setNewName(null)}>Cancel</button>
          </form>
        ) : (
          <h1>{list.name}</h1>
        )}
        {editable && !renaming && (
          <div className="list-head__actions">
            <button type="button" className="btn btn-ghost" onClick={() => setNewName(list.name)}>
              Rename
            </button>
            <button type="button" className="btn btn-ghost" onClick={() => run(() => api.updateList(list.id, list.name, !list.isPublic))}>
              {list.isPublic ? 'Public, make private' : 'Private, make public'}
            </button>
            <button
              type="button"
              className="btn btn-ghost"
              onClick={() => window.confirm(`Delete ${list.name}?`) && run(() => api.deleteList(list.id), () => navigate('/lists'))}
            >
              Delete list
            </button>
          </div>
        )}
      </header>
      {movies.length === 0 ? (
        <StateMessage title="This list is empty" text="Open a movie and choose a list to save it." />
      ) : (
        <div className="film-grid">
          {movies.map((movie, index) => (
            <div key={movie.id}>
              <MovieCard movie={movie} index={index} />
              {owner && (
                <button type="button" className="list-remove" onClick={() => run(() => api.removeFromList(list.id, movie.id))}>
                  Remove
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </>
  );
}

function Overview() {
  const { isAuthenticated, notify } = useAuth();
  const [tab, setTab] = useState(isAuthenticated ? 'mine' : 'public');
  const [name, setName] = useState('');
  const [isPublic, setPublic] = useState(false);
  const mine = tab === 'mine' && isAuthenticated;
  const { data, error, loading, reload } = useAsync(
    (signal) => (mine ? api.getMyLists(signal) : api.getPublicLists(signal)),
    [mine]
  );

  const create = async (event) => {
    event.preventDefault();
    if (!name.trim()) return;
    try {
      await api.createList(name.trim(), isPublic);
      setName('');
      setPublic(false);
      reload();
    } catch (failure) {
      notify(failure.message, 'warning');
    }
  };

  return (
    <>
      <h1 className="section-title">Movie lists</h1>
      <div className="list-tabs">
        {isAuthenticated && (
          <button type="button" aria-pressed={mine} onClick={() => setTab('mine')}>My lists</button>
        )}
        <button type="button" aria-pressed={!mine} onClick={() => setTab('public')}>Public lists</button>
      </div>
      {mine && (
        <form className="list-form" onSubmit={create}>
          <input value={name} maxLength={100} onChange={(event) => setName(event.target.value)} placeholder="Name your new list" aria-label="List name" />
          <label>
            <input type="checkbox" checked={isPublic} onChange={(event) => setPublic(event.target.checked)} /> Public
          </label>
          <button type="submit" className="btn btn-cm">Create list</button>
        </form>
      )}
      {error ? (
        <Problem error={error} onRetry={reload} />
      ) : loading ? (
        <p>Loading lists</p>
      ) : data.length === 0 ? (
        <StateMessage title="No lists yet" text={mine ? 'Create your first list above.' : 'Nobody has shared a list yet.'} />
      ) : (
        <div className="shelf">
          {data.map((list) => (
            <Link key={list.id} to={`/lists/${list.id}`} className={`list-card list-card--${list.listType}`}>
              <h2>{list.name}</h2>
              <span>{list.isPublic ? 'Public' : 'Private'}</span>
            </Link>
          ))}
        </div>
      )}
    </>
  );
}

export default function ListsPage() {
  const { id } = useParams();
  const { isAuthenticated } = useAuth();

  return <div className="container lists">{id ? <ListView id={id} /> : <Overview key={String(isAuthenticated)} />}</div>;
}
