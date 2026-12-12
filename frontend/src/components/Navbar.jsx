import { useEffect, useState } from 'react';
import { Dropdown, Nav, Navbar as BsNavbar } from 'react-bootstrap';
import { Link, NavLink } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { LogoIcon, LogoutIcon, SearchIcon } from './Icons';

export default function Navbar() {
  const { user, isAuthenticated, openAuth, logout } = useAuth();
  const [scrolled, setScrolled] = useState(false);
  const [expanded, setExpanded] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 24);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  const close = () => setExpanded(false);

  return (
    <BsNavbar
      expand="md"
      fixed="top"
      expanded={expanded}
      onToggle={setExpanded}
      className={`cm-nav${scrolled || expanded ? ' is-solid' : ''}`}
    >
      <div className="container">
        <BsNavbar.Brand as={Link} to="/" className="cm-brand" onClick={close}>
          <LogoIcon />
          <span>
            Cine<strong>Match</strong>
          </span>
        </BsNavbar.Brand>
        <BsNavbar.Toggle aria-controls="cm-nav-menu" />
        <BsNavbar.Collapse id="cm-nav-menu">
          <Nav className="me-auto cm-links">
            <Nav.Link as={NavLink} to="/" end onClick={close}>
              Home
            </Nav.Link>
            <Nav.Link as={NavLink} to="/movies" onClick={close}>
              Browse
            </Nav.Link>
            <Nav.Link as={NavLink} to="/lists" onClick={close}>
              Lists
            </Nav.Link>
          </Nav>
          <div className="cm-actions">
            <Link to="/movies" className="cm-search-btn" onClick={close}>
              <SearchIcon />
              <span>Search films</span>
            </Link>
            {isAuthenticated ? (
              <Dropdown align="end">
                <Dropdown.Toggle as="button" className="cm-user" id="cm-user-menu">
                  <span className="cm-user__avatar">{user.username.charAt(0).toUpperCase()}</span>
                  <span className="cm-user__name">{user.username}</span>
                </Dropdown.Toggle>
                <Dropdown.Menu className="cm-menu">
                  <Dropdown.Header>{user.email}</Dropdown.Header>
                  <Dropdown.Item
                    as="button"
                    onClick={() => {
                      close();
                      logout();
                    }}
                  >
                    <LogoutIcon /> Log out
                  </Dropdown.Item>
                </Dropdown.Menu>
              </Dropdown>
            ) : (
              <div className="cm-auth-buttons">
                <button type="button" className="btn btn-ghost" onClick={() => openAuth('login')}>
                  Log in
                </button>
                <button type="button" className="btn btn-cm" onClick={() => openAuth('register')}>
                  Sign up
                </button>
              </div>
            )}
          </div>
        </BsNavbar.Collapse>
      </div>
    </BsNavbar>
  );
}
