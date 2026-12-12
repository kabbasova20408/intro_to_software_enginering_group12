import { formatScore } from '../utils/format';

export default function ScoreBadge({ value, size = 'md' }) {
  return (
    <span className={`score-badge score-badge--${size}`} title="Average score out of 10">
      {formatScore(value)}
    </span>
  );
}
