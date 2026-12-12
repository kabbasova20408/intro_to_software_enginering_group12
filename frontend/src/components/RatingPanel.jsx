import { useEffect, useState } from 'react';
import { createRating, deleteRating, findMyRating, updateRating } from '../api/ratings';
import { MAX_COMMENT_LENGTH } from '../config';
import { useAuth } from '../context/AuthContext';
import { CheckIcon, StarIcon, TrashIcon } from './Icons';

const LABELS = ['Tap a star to rate', 'Poor', 'Fair', 'Good', 'Great', 'Masterpiece'];

function describeError(error) {
  if (error.details?.length) {
    return error.details.map((item) => item.message).join(' ');
  }
  return error.message;
}

export default function RatingPanel({ movie }) {
  const { isAuthenticated, openAuth, notify } = useAuth();
  const [loading, setLoading] = useState(false);
  const [existing, setExisting] = useState(null);
  const [score, setScore] = useState(0);
  const [hover, setHover] = useState(0);
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    setExisting(null);
    setScore(0);
    setComment('');
    setError('');

    if (!isAuthenticated) {
      setLoading(false);
      return undefined;
    }

    const controller = new AbortController();
    setLoading(true);

    findMyRating(movie.id, controller.signal)
      .then((rating) => {
        setExisting(rating);
        setScore(rating?.score ?? 0);
        setComment(rating?.comment ?? '');
      })
      .catch((failure) => {
        if (failure.name !== 'AbortError') setError(describeError(failure));
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, [isAuthenticated, movie.id]);

  const save = async () => {
    if (score < 1) {
      setError('Pick a star rating first.');
      return;
    }

    setBusy(true);
    setError('');

    const payload = {
      movieId: movie.id,
      score,
      comment: comment.trim() === '' ? null : comment.trim()
    };

    try {
      const saved = existing
        ? await updateRating(existing.id, payload)
        : await createRating(payload);
      setExisting(saved);
      notify(existing ? 'Your rating was updated.' : 'Thanks! Your rating was saved.');
    } catch (failure) {
      setError(describeError(failure));
    } finally {
      setBusy(false);
    }
  };

  const remove = async () => {
    setBusy(true);
    setError('');
    try {
      await deleteRating(existing.id);
      setExisting(null);
      setScore(0);
      setComment('');
      notify('Your rating was removed.', 'info');
    } catch (failure) {
      setError(describeError(failure));
    } finally {
      setBusy(false);
    }
  };

  if (!isAuthenticated) {
    return (
      <section className="rate-card rate-card--guest">
        <h3>Rate this film</h3>
        <div className="rate-stars rate-stars--locked" aria-hidden="true">
          {[1, 2, 3, 4, 5].map((value) => (
            <StarIcon key={value} filled={false} />
          ))}
        </div>
        <p>Log in to give {movie.title} a score from 1 to 5.</p>
        <div className="rate-card__actions">
          <button type="button" className="btn btn-cm" onClick={() => openAuth('login')}>
            Log in
          </button>
          <button type="button" className="btn btn-ghost" onClick={() => openAuth('register')}>
            Create account
          </button>
        </div>
      </section>
    );
  }

  const shown = hover || score;
  const changed =
    !existing || existing.score !== score || (existing.comment ?? '') !== comment.trim();

  return (
    <section className="rate-card">
      <div className="rate-card__head">
        <h3>{existing ? 'Your rating' : 'Rate this film'}</h3>
        {existing && (
          <span className="rate-card__saved">
            <CheckIcon /> Saved
          </span>
        )}
      </div>

      {loading ? (
        <div className="skeleton skeleton--line" style={{ height: '3rem' }} />
      ) : (
        <>
          <div className="rate-stars" onMouseLeave={() => setHover(0)}>
            {[1, 2, 3, 4, 5].map((value) => (
              <button
                key={value}
                type="button"
                className={`rate-star${value <= shown ? ' is-on' : ''}`}
                onMouseEnter={() => setHover(value)}
                onFocus={() => setHover(value)}
                onBlur={() => setHover(0)}
                onClick={() => setScore(value)}
                aria-label={`${value} star${value > 1 ? 's' : ''}`}
                aria-pressed={score === value}
              >
                <StarIcon />
              </button>
            ))}
          </div>
          <p className="rate-label">{LABELS[shown]}</p>

          <label htmlFor="rating-comment" className="rate-comment-label">
            Comment <span>(optional)</span>
          </label>
          <textarea
            id="rating-comment"
            className="rate-comment"
            rows={3}
            maxLength={MAX_COMMENT_LENGTH}
            value={comment}
            onChange={(event) => setComment(event.target.value)}
            placeholder="What did you think?"
          />
          <div className="rate-count">
            {comment.length} / {MAX_COMMENT_LENGTH}
          </div>

          {error && (
            <div className="auth-alert" role="alert">
              {error}
            </div>
          )}

          <div className="rate-card__actions">
            <button
              type="button"
              className="btn btn-cm"
              onClick={save}
              disabled={busy || !changed}
            >
              {busy ? 'Saving...' : existing ? 'Update rating' : 'Save rating'}
            </button>
            {existing && (
              <button type="button" className="btn btn-ghost" onClick={remove} disabled={busy}>
                <TrashIcon /> Remove
              </button>
            )}
          </div>
        </>
      )}
    </section>
  );
}
