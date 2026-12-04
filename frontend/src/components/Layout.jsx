/**
 * Shared application shell (sidebar, mobile drawer, header, search, refresh action, bottom bar).
 * All navigation menus share the same navItems source so no route is lost on smaller viewports.
 */
import React, { useEffect, useRef, useState } from 'react';
import { NavLink, useLocation, useNavigate } from 'react-router';
import {
  LayoutDashboard, Film, CalendarDays, Armchair, Ticket, History as HistoryIcon, Building2,
  Menu, Search, Bell, ChevronDown, LogOut, Clapperboard, CircleHelp,
  X, RefreshCw, Bot
} from 'lucide-react';
import { AssistantSeamModal, AssistantSidebarCard } from './N8nAssistantSeam';

const navItems = [
  { path: '/', name: 'Overview', mobileName: 'Home', icon: LayoutDashboard, searchPlaceholder: 'Filter shows & bookings…' },
  { path: '/movies', name: 'Movies', mobileName: 'Movies', icon: Film, searchPlaceholder: 'Search movies…' },
  { path: '/showtimes', name: 'Showtimes', mobileName: 'Shows', icon: CalendarDays, searchPlaceholder: 'Search showtimes…' },
  { path: '/seats', name: 'Seat overview', mobileName: 'Seats', icon: Armchair, searchPlaceholder: 'Filter screenings…' },
  { path: '/reservations', name: 'Reservations', mobileName: 'Bookings', icon: Ticket, searchPlaceholder: 'Search customer, ID, movie…' },
  { path: '/history', name: 'History', mobileName: 'History', icon: HistoryIcon, searchPlaceholder: 'Search history, ID, customer, movie…' },
  { path: '/profile', name: 'Cinema profile', mobileName: 'Profile', icon: Building2, searchPlaceholder: 'Search this page…' },
];
const pageByPath = Object.fromEntries(navItems.map((item) => [item.path, item]));

/**
 * First greeting message shown by the chatbot.
 *
 * Because isGreeting is true, this message is not sent
 * in the AI conversation history.
 */
const INITIAL_ASSISTANT_MESSAGE = {
  role: 'assistant',
  text:
    'ආයුබෝවන්! 👋 මම Cine Cinema AI Assistant. ' +
    'Movies, showtimes, bookings සහ cinema management ' +
    'ගැන මගෙන් අහන්න පුළුවන්.',
  actionId: null,
  isGreeting: true,
};

export default function Layout({
  children, logout, query, setQuery, notice, refresh, refreshing, cinemaName, cinemaEmail,onSendChat,
}) {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [userOpen, setUserOpen] = useState(false);
  const [assistantOpen, setAssistantOpen] = useState(false);
  /**
   * Keep chat history inside Layout.
   *
   * Even if the chatbot modal is closed, the messages stay
   * because Layout remains mounted.
   */
const [assistantMessages, setAssistantMessages] = useState(
  () => [{ ...INITIAL_ASSISTANT_MESSAGE }]
);

  const searchInputRef = useRef(null);
  const userMenuRef = useRef(null);
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const currentPage = pageByPath[pathname] || pageByPath['/'];
  const pageTitle = currentPage.name;
  const searchDisabled = pathname === '/profile';

  // Close transient menus whenever the route changes.
  useEffect(() => {
    setMobileOpen(false);
    setSearchOpen(false);
    setUserOpen(false);
  }, [pathname]);

  // Lock body scroll and close the mobile drawer on Escape.
  useEffect(() => {
    if (!mobileOpen) return undefined;
    const previous = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const onKey = (event) => {
      if (event.key === 'Escape') setMobileOpen(false);
    };
    window.addEventListener('keydown', onKey);
    return () => {
      document.body.style.overflow = previous;
      window.removeEventListener('keydown', onKey);
    };
  }, [mobileOpen]);

  // Close the user dropdown on outside click or Escape.
  useEffect(() => {
    if (!userOpen) return undefined;
    const onMouseDown = (event) => {
      if (userMenuRef.current && !userMenuRef.current.contains(event.target)) {
        setUserOpen(false);
      }
    };
    const onKeyDown = (event) => {
      if (event.key === 'Escape') setUserOpen(false);
    };
    window.addEventListener('mousedown', onMouseDown);
    window.addEventListener('keydown', onKeyDown);
    return () => {
      window.removeEventListener('mousedown', onMouseDown);
      window.removeEventListener('keydown', onKeyDown);
    };
  }, [userOpen]);

  // Support Ctrl+K / Cmd+K to jump straight to the page search input.
  useEffect(() => {
    const onShortcut = (event) => {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        if (searchDisabled) return;
        setSearchOpen(true);
        requestAnimationFrame(() => searchInputRef.current?.focus());
      }
    };
    window.addEventListener('keydown', onShortcut);
    return () => window.removeEventListener('keydown', onShortcut);
  }, [searchDisabled]);

  const navContent = (
    <>
      <button type="button" className="brand" onClick={() => { navigate('/'); setMobileOpen(false); }}>
        <div className="brand-mark"><Clapperboard size={22} /></div>
        <div className="brand-copy">
          <strong>{cinemaName || 'Cine Cinema'}</strong>
          <span>MANAGEMENT STUDIO</span>
        </div>
      </button>
      <div className="sidebar-label">WORKSPACE</div>
      <nav className="sidebar-nav" aria-label="Main pages">
        {navItems.map(({ path, name, icon: Icon }) => (
          <NavLink
            end={path === '/'}
            key={path}
            to={path}
            onClick={() => setMobileOpen(false)}
            className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
          >
            <Icon size={19} />
            <span>{name}</span>
            {path === '/reservations' && <span className="nav-ping" aria-hidden="true" />}
          </NavLink>
        ))}
      </nav>
      <div className="sidebar-bottom">
        <AssistantSidebarCard onOpen={() => { setMobileOpen(false); setAssistantOpen(true); }} />
        <div className="side-footer">
          <CircleHelp size={17} />
          <span>Cine Cinema Studio</span>
        </div>
      </div>
    </>
  );

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">Skip to page content</a>
      <aside className="sidebar desktop-sidebar">{navContent}</aside>

      {mobileOpen && (
        <div className="mobile-mask" onMouseDown={() => setMobileOpen(false)}>
          <aside
            className="sidebar mobile-sidebar"
            aria-label="Mobile navigation drawer"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <button
              type="button"
              className="mobile-close icon-button"
              onClick={() => setMobileOpen(false)}
              aria-label="Close menu"
            >
              <X size={19} />
            </button>
            {navContent}
          </aside>
        </div>
      )}

      <div className="main-column">
        <header className="topbar">
          <button
            type="button"
            className="hamburger icon-button"
            onClick={() => setMobileOpen(true)}
            aria-label="Open navigation menu"
            aria-expanded={mobileOpen}
          >
            <Menu size={21} />
          </button>
          <div className="topbar-crumb">Workspace <span>/</span> <strong>{pageTitle}</strong></div>
          <strong className="mobile-page-title">{pageTitle}</strong>

          <div className="topbar-right">
            {!searchDisabled && (
              <>
                <button
                  type="button"
                  className="mobile-search-toggle icon-button"
                  aria-label={searchOpen ? 'Close search' : 'Open search'}
                  aria-expanded={searchOpen}
                  onClick={() => {
                    setSearchOpen((prev) => {
                      const next = !prev;
                      if (next) requestAnimationFrame(() => searchInputRef.current?.focus());
                      return next;
                    });
                  }}
                >
                  {searchOpen ? <X size={20} /> : <Search size={20} />}
                </button>
                <div className={`searchbar ${searchOpen ? 'mobile-search-open' : ''}`}>
                  <Search size={17} aria-hidden="true" />
                  <input
                    ref={searchInputRef}
                    aria-label="Search current page"
                    placeholder={currentPage.searchPlaceholder}
                    value={query}
                    onChange={(event) => setQuery(event.target.value)}
                  />
                  {query ? (
                    <button
                      type="button"
                      className="search-clear"
                      aria-label="Clear search"
                      onClick={() => setQuery('')}
                    >
                      <X size={14} />
                    </button>
                  ) : (
                    <span className="kbd">⌘ K</span>
                  )}
                </div>
              </>
            )}

            <button
              type="button"
              className="icon-button topbar-refresh"
              onClick={() => refresh()}
              disabled={refreshing}
              title="Refresh workspace data"
              aria-label="Refresh workspace data"
            >
              <RefreshCw size={18} className={refreshing ? 'spin' : ''} />
            </button>

            <span className="topbar-separator" />
            <button
              type="button"
              className="notif icon-button"
              title="Notifications coming soon"
              onClick={() => notice('Alerts and notifications are planned for an upcoming update.')}
              aria-label="Notifications (coming soon)"
            >
              <Bell size={19} />
              <span className="notif-dot" aria-hidden="true" />
            </button>

            <div className="avatar-wrap" ref={userMenuRef}>
              <button
                type="button"
                className="user-button"
                onClick={() => setUserOpen((value) => !value)}
                aria-label="Open manager account menu"
                aria-expanded={userOpen}
              >
                <div className="avatar">CM</div>
                <span className="avatar-text">
                  <strong>{cinemaName || 'Cinema Manager'}</strong>
                  <small>{cinemaEmail || 'Manager account'}</small>
                </span>
                <ChevronDown size={16} />
              </button>
              {userOpen && (
                <div className="user-menu" role="menu">
                  <button
                    type="button"
                    role="menuitem"
                    onClick={() => { setUserOpen(false); navigate('/profile'); }}
                  >
                    <Building2 size={16} /> Cinema profile
                  </button>
                  <button
                    type="button"
                    role="menuitem"
                    onClick={async () => {
                      setUserOpen(false);
                      await logout('Signed out. All active sessions for your manager account have been invalidated.');
                      navigate('/login', { replace: true });
                    }}
                  >
                    <LogOut size={16} /> Sign out
                  </button>
                </div>
              )}
            </div>
          </div>
        </header>

        <main id="main-content" className="page-container">{children}</main>
        <footer className="main-footer">
          © {new Date().getFullYear()} Cine Cinema · Cinema Manager Studio
          <span>One cinema. One seamless experience.</span>
        </footer>
      </div>

      {/* Quick thumb-reach navigation for phones; Seats, History, and Profile remain in the drawer. */}
      <nav className="mobile-bottom-nav" aria-label="Quick mobile navigation">
        {navItems
          .filter((item) => ['/', '/movies', '/showtimes', '/reservations'].includes(item.path))
          .map(({ path, mobileName, icon: Icon }) => (
            <NavLink
              key={path}
              to={path}
              end={path === '/'}
              className={({ isActive }) => `bottom-nav-item ${isActive ? 'active' : ''}`}
            >
              <Icon size={19} />
              <span>{mobileName}</span>
            </NavLink>
          ))}
      </nav>

      {/* Floating AI Assistant Button */}
<button
  type="button"
  className="assistant-floating-button"
  onClick={() => setAssistantOpen(true)}
  aria-label="Open Cinema AI Assistant"
  aria-expanded={assistantOpen}
>
  <Bot size={22} />
  <span>AI Assistant</span>
</button>


{/* Working AI Chatbot */}
{assistantOpen && (

  <AssistantSeamModal

  // Close the modal.
  onClose={() => setAssistantOpen(false)}

  // Backend AI request function.
  onSendChat={onSendChat}

  // Previous conversation messages.
  messages={assistantMessages}

  // Function to update messages.
  setMessages={setAssistantMessages}

  // Function for the New Chat button.
  onNewChat={() => {
    setAssistantMessages([
      { ...INITIAL_ASSISTANT_MESSAGE }
    ]);
  }}

  // Safe navigation.
  onNavigate={(path) => {
    setAssistantOpen(false);
    navigate(path);
  }}

/>

)}
    </div>
  );
}
