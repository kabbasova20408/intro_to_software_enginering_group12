import { StarIcon } from './Icons';

export default function StarRating({ value = 0, size = '1rem', label }) {
  const percent = Math.max(0, Math.min(100, (value / 5) * 100));
  const stars = [0, 1, 2, 3, 4];

  return (
    <span
      className="stars"
      style={{ fontSize: size }}
      role="img"
      aria-label={label ?? `${value.toFixed(1)} out of 5 stars`}
    >
      <span className="stars__layer stars__layer--empty">
        {stars.map((star) => (
          <StarIcon key={star} />
        ))}
      </span>
      <span className="stars__layer stars__layer--full" style={{ width: `${percent}%` }}>
        {stars.map((star) => (
          <StarIcon key={star} />
        ))}
      </span>
    </span>
  );
}
