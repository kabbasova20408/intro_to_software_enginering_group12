import { getNewReleases } from '../api/movies';
import { HERO_SLIDES, MOSAIC_SIZE } from '../config';
import GenreStrip from '../components/GenreStrip';
import Hero from '../components/Hero';
import NewReleases from '../components/NewReleases';
import SearchPill from '../components/SearchPill';
import { CardSkeleton, HeroSkeleton } from '../components/Skeleton';
import StateMessage from '../components/StateMessage';
import Suggestions from '../components/Suggestions';
import useAsync from '../hooks/useAsync';

export default function HomePage() {
  const { data, error, loading, reload } = useAsync((signal) => getNewReleases(signal), []);

  if (error) {
    return (
      <div className="container page__center">
        <StateMessage
          tone="error"
          title="We could not load the movies"
          text={error.message}
          actionLabel="Try again"
          onAction={reload}
        />
      </div>
    );
  }

  if (!data || (loading && data.length === 0)) {
    return (
      <>
        <HeroSkeleton />
        <section className="releases">
          <div className="container">
            <h2 className="section-title">New Releases</h2>
            <p className="section-sub">Our most recently released films.</p>
            <div className="mosaic">
              <div className="mosaic__big">
                <CardSkeleton variant="tall" />
              </div>
              {[0, 1, 2, 3].map((item) => (
                <div className="mosaic__small" key={item}>
                  <CardSkeleton variant="wide" />
                </div>
              ))}
            </div>
          </div>
        </section>
      </>
    );
  }

  if (data.length === 0) {
    return (
      <div className="container page__center">
        <StateMessage title="No movies yet" text="The catalog is empty. Please check back soon." />
      </div>
    );
  }

  const featured = [...data]
    .sort((a, b) => (b.popularity ?? 0) - (a.popularity ?? 0))
    .slice(0, HERO_SLIDES);

  return (
    <>
      <Hero movies={featured} />
      <NewReleases movies={data.slice(0, MOSAIC_SIZE)} />
      <Suggestions />
      <GenreStrip />
      <SearchPill />
    </>
  );
}
