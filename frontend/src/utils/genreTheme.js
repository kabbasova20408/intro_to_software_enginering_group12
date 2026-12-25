const THEMES = {
  Action: ['#ff5f6d', '#ffc371'],
  Adventure: ['#14b8a6', '#a3e635'],
  Animation: ['#fbbf24', '#f472b6'],
  Comedy: ['#fde047', '#fb923c'],
  Crime: ['#f43f5e', '#7c3aed'],
  Documentary: ['#0ea5e9', '#14b8a6'],
  Drama: ['#ec4899', '#8b5cf6'],
  Family: ['#34d399', '#60a5fa'],
  Fantasy: ['#a78bfa', '#f0abfc'],
  Foreign: ['#f97316', '#db2777'],
  History: ['#fbbf24', '#ea580c'],
  Horror: ['#7c3aed', '#e11d48'],
  Music: ['#22d3ee', '#e879f9'],
  Mystery: ['#6366f1', '#0ea5e9'],
  Romance: ['#ff6b9d', '#ffb199'],
  'Science Fiction': ['#22d3ee', '#6366f1'],
  Thriller: ['#ef4444', '#3b4cca'],
  'TV Movie': ['#94a3b8', '#f472b6'],
  War: ['#84cc16', '#0f766e'],
  Western: ['#f59e0b', '#dc2626']
};

export const GENRES = Object.keys(THEMES);

const FALLBACK = ['#38bdf8', '#a78bfa'];

export function themeFor(genre) {
  const [from, to] = THEMES[genre] ?? FALLBACK;
  return { from, to };
}

export function movieTheme(movie) {
  const [first, second] = movie.genres ?? [];
  const main = themeFor(first);
  const accent = themeFor(second ?? first);
  return { from: main.from, to: main.to, accent: accent.to };
}

export function seeded(id) {
  return (salt) => {
    const value = Math.sin(id * 12.9898 + salt * 78.233) * 43758.5453;
    return value - Math.floor(value);
  };
}