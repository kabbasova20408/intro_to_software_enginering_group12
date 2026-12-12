import 'bootstrap/dist/css/bootstrap.min.css';
import '@fontsource/mulish/400.css';
import '@fontsource/mulish/600.css';
import '@fontsource/mulish/700.css';
import '@fontsource/mulish/800.css';
import '@fontsource/mulish/900.css';
import './styles/theme.css';
import './styles/layout.css';
import './styles/movie.css';
import './styles/home.css';
import './styles/catalog.css';
import './styles/detail.css';
import './styles/auth.css';
import './styles/lists.css';
import React from 'react';
import ReactDOM from 'react-dom/client';
import App from './App.jsx';

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
);
