import { Link } from 'react-router-dom';
import StateMessage from '../components/StateMessage';

export default function NotFoundPage() {
  return (
    <div className="container page__center">
      <StateMessage title="This page does not exist" text="The link may be broken or the page may have moved." />
      <Link to="/" className="btn btn-cm">
        Back to the home page
      </Link>
    </div>
  );
}
