import { Link } from 'react-router-dom';
import { LogoIcon } from './Icons';

export default function Footer() {
  return (
    <footer className="site-footer">
      <div className="container site-footer__inner">
        <Link to="/" className="site-footer__brand">
          <LogoIcon />
          <span>
            Cine<strong>Match</strong>
          </span>
        </Link>
      </div>
    </footer>
  );
}
