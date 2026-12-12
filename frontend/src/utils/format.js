const dateFormat = new Intl.DateTimeFormat('en-US', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  timeZone: 'UTC'
});

const numberFormat = new Intl.NumberFormat('en-US');

const moneyFormat = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  notation: 'compact',
  maximumFractionDigits: 1
});

export function formatDate(value) {
  if (!value) return 'Unknown';
  const date = new Date(`${value}T00:00:00Z`);
  return Number.isNaN(date.getTime()) ? 'Unknown' : dateFormat.format(date);
}

export function formatRuntime(minutes) {
  if (!minutes) return 'Unknown';
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  if (hours === 0) return `${rest}m`;
  return rest === 0 ? `${hours}h` : `${hours}h ${rest}m`;
}

export function formatNumber(value) {
  return value === null || value === undefined ? 'Unknown' : numberFormat.format(value);
}

export function formatMoney(value) {
  return value ? moneyFormat.format(value) : 'Not available';
}

export function formatLanguage(code) {
  if (!code) return 'Unknown';
  try {
    return new Intl.DisplayNames(['en'], { type: 'language' }).of(code) ?? code.toUpperCase();
  } catch {
    return code.toUpperCase();
  }
}

export function formatScore(value) {
  return value ? value.toFixed(1) : 'NR';
}

export function toStars(voteAverage) {
  return voteAverage ? Math.max(0, Math.min(5, voteAverage / 2)) : 0;
}

export function initialOf(title) {
  const match = (title ?? '').match(/[A-Za-z0-9]/);
  return match ? match[0].toUpperCase() : '?';
}
