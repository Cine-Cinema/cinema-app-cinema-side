/**
 * Movie catalog management: list/search, create, edit, delete, and poster upload/replace/delete.
 * Metadata writes use JSON (MovieRequest); posters use multipart/form-data field "file".
 * Movies with an attached poster or scheduled showtimes are protected from deletion (409 Conflict).
 */
import React, { useMemo, useState, useEffect } from 'react';
import { useSearchParams } from 'react-router';
import {
  Film, Plus, Pencil, Trash2, Clock3, ImagePlus,
  ImageOff, Upload, Info
} from 'lucide-react';
import { ConfirmModal, EmptyState, Modal, Poster } from '../components/UI';
import { validatePosterFile } from '../lib/api';

const blankForm = { title: '', description: '', durationMinutes: 120 };

export default function Movies({
  movies,
  query,
  posterVersion = 0,
  onSave,
  onDelete,
  onPoster,
  notice,
}) {
  const [searchParams, setSearchParams] = useSearchParams();
  const [modal, setModal] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(blankForm);
  const [formError, setFormError] = useState('');
  const [busy, setBusy] = useState(false);

  const [posterMovie, setPosterMovie] = useState(null);
  const [posterFile, setPosterFile] = useState(null);
  const [posterPreviewUrl, setPosterPreviewUrl] = useState('');
  const [posterError, setPosterError] = useState('');
  const [fileInputKey, setFileInputKey] = useState(0);

  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleteError, setDeleteError] = useState('');
  const [confirmRemovePoster, setConfirmRemovePoster] = useState(false);

  const filtered = useMemo(() => movies.filter((movie) =>
    `${movie.title} ${movie.description || ''}`.toLowerCase().includes(query.trim().toLowerCase())
  ), [movies, query]);

  useEffect(() => {
    if (searchParams.get('new') === '1') {
      openNew();
      const next = new URLSearchParams(searchParams);
      next.delete('new');
      setSearchParams(next, { replace: true });
    }
  }, [searchParams, setSearchParams]);

  // Create and revoke an object URL for instant client-side poster inspection.
  useEffect(() => {
    if (!posterFile) {
      setPosterPreviewUrl('');
      return undefined;
    }
    const url = URL.createObjectURL(posterFile);
    setPosterPreviewUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [posterFile]);

  function openNew() {
    setEditing(null);
    setForm({ ...blankForm });
    setFormError('');
    setModal(true);
  }

  function openEdit(movie) {
    setEditing(movie);
    setForm({
      title: movie.title || '',
      description: movie.description || '',
      durationMinutes: movie.durationMinutes || 120,
    });
    setFormError('');
    setModal(true);
  }

  async function save(event) {
    event.preventDefault();
    setBusy(true);
    setFormError('');
    try {
      await onSave(form, editing);
      setModal(false);
    } catch (error) {
      setFormError(error.message || 'Unable to save movie.');
      notice(error.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  async function confirmDeleteMovie() {
    if (!deleteTarget || busy) return;
    setBusy(true);
    setDeleteError('');
    try {
      await onDelete(deleteTarget);
      setDeleteTarget(null);
    } catch (error) {
      const hint = error.status === 409
        ? 'Cannot delete: remove any poster first and ensure no showtimes reference this movie.'
        : error.message;
      setDeleteError(hint);
      notice(hint, 'error');
    } finally {
      setBusy(false);
    }
  }

  function openPoster(movie) {
    setPosterMovie(movie);
    setPosterFile(null);
    setPosterError('');
    setConfirmRemovePoster(false);
    setFileInputKey((v) => v + 1);
  }

  function handlePosterFileSelect(event) {
    const file = event.target.files?.[0] || null;
    setPosterError('');
    if (!file) {
      setPosterFile(null);
      return;
    }
    try {
      validatePosterFile(file);
      setPosterFile(file);
    } catch (error) {
      setPosterFile(null);
      setPosterError(error.message);
    }
  }

  async function savePoster(event) {
    event.preventDefault();
    setPosterError('');
    try {
      validatePosterFile(posterFile);
    } catch (error) {
      setPosterError(error.message);
      return;
    }

    setBusy(true);
    try {
      await onPoster(posterMovie, posterMovie.posterUrl ? 'replace' : 'upload', posterFile);
      setPosterMovie(null);
    } catch (error) {
      setPosterError(error.message || 'Unable to upload poster.');
      notice(error.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  async function executeDeletePoster() {
    if (!posterMovie || busy) return;
    setBusy(true);
    setPosterError('');
    try {
      await onPoster(posterMovie, 'delete');
      setConfirmRemovePoster(false);
      setPosterMovie(null);
    } catch (error) {
      setPosterError(error.message || 'Unable to remove poster.');
      setConfirmRemovePoster(false);
      notice(error.message, 'error');
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <div className="page-intro">
        <div>
          <div className="eyebrow"><span className="eyebrow-line" /> CONTENT LIBRARY</div>
          <h1>Movie collection <span className="muted-sup">{movies.length}</span></h1>
          <p>Create movies, update metadata, and manage their posters.</p>
        </div>
        <button type="button" className="button button-primary" onClick={openNew}>
          <Plus size={18} /> Add movie
        </button>
      </div>

      <div className="toolbar">
        <div className="toolbar-hint"><Film size={17} /> {filtered.length} movies</div>
        <span className="toolbar-trailing">JPEG, PNG or WebP posters · max 2 MB</span>
      </div>

      {filtered.length ? (
        <div className="movie-grid">
          {filtered.map((movie) => (
            <article className="movie-card" key={movie.id}>
              <Poster movie={movie} cacheBust={posterVersion} />
              <div className="movie-content">
                <div className="movie-kicker"><span className="mini-dot" /> CINE CINEMA LIBRARY</div>
                <h3>{movie.title}</h3>
                <p>{movie.description || 'No description provided.'}</p>
                <div className="movie-meta">
                  <Clock3 size={15} /> {movie.durationMinutes || '—'} min <span>•</span> Movie #{movie.id}
                </div>
                <div className="movie-buttons movie-actions-wrap">
                  <button
                    type="button"
                    className="subtle-button"
                    onClick={() => openEdit(movie)}
                    disabled={busy}
                  >
                    <Pencil size={15} /> Edit
                  </button>
                  <button
                    type="button"
                    className="subtle-button"
                    onClick={() => openPoster(movie)}
                    disabled={busy}
                    title="Upload or replace poster"
                  >
                    <ImagePlus size={15} /> Poster
                  </button>
                  <button
                    type="button"
                    className="icon-button delete-icon"
                    onClick={() => { setDeleteError(''); setDeleteTarget(movie); }}
                    disabled={busy}
                    aria-label={`Delete ${movie.title}`}
                    title="Delete movie"
                  >
                    <Trash2 size={16} />
                  </button>
                </div>
              </div>
            </article>
          ))}
        </div>
      ) : (
        <EmptyState
          title="No matching movies"
          message="Try another search or add a new movie."
          icon={Film}
        />
      )}

      {modal && (
        <Modal
          title={editing ? 'Edit movie' : 'Add a new movie'}
          subtitle="Enter movie details for your cinema catalog."
          onClose={() => !busy && setModal(false)}
        >
          <form className="modal-form" onSubmit={save}>
            {formError && (
              <div className="reservation-action-error" role="alert">{formError}</div>
            )}
            <label>
              Movie title <span>*</span>
              <input
                autoFocus
                required
                maxLength={150}
                value={form.title}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
              />
            </label>
            <label>
              Description ({String(form.description || '').length}/500)
              <textarea
                rows="4"
                maxLength={500}
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
              />
            </label>
            <label>
              Duration in minutes <span>*</span>
              <input
                type="number"
                min="1"
                step="1"
                required
                value={form.durationMinutes}
                onChange={(e) => setForm({ ...form, durationMinutes: e.target.value })}
              />
            </label>
            <div className="form-note">
              <Info size={17} />
              {editing
                ? 'Updating a movie refreshes the published catalog for all its screenings.'
                : 'Create the movie first; then upload its poster from the movie card.'}
            </div>
            <div className="modal-actions">
              <button
                type="button"
                className="outline-button"
                onClick={() => setModal(false)}
                disabled={busy}
              >
                Cancel
              </button>
              <button className="button button-primary" type="submit" disabled={busy}>
                {busy ? 'Saving…' : 'Save movie'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {posterMovie && !confirmRemovePoster && (
        <Modal
          title={`Manage poster · ${posterMovie.title}`}
          subtitle="JPEG, PNG or WebP, maximum 2 MB."
          onClose={() => !busy && setPosterMovie(null)}
        >
          <form className="modal-form" onSubmit={savePoster}>
            <div className="poster-preview-panel">
              {posterPreviewUrl ? (
                <div className="movie-art movie-art--small poster-local-preview">
                  <img src={posterPreviewUrl} alt="Selected poster" />
                </div>
              ) : (
                <Poster movie={posterMovie} small cacheBust={posterVersion} />
              )}
              <div>
                <strong>
                  {posterPreviewUrl
                    ? 'Ready to upload selected image'
                    : posterMovie.posterUrl
                      ? 'Poster is uploaded'
                      : 'No poster uploaded yet'}
                </strong>
                <p>
                  {posterPreviewUrl
                    ? 'Click below to validate and save this poster image.'
                    : 'This artwork is displayed across your cinema catalog.'}
                </p>
              </div>
            </div>

            {posterError && (
              <div className="reservation-action-error" role="alert">{posterError}</div>
            )}

            <label>
              Choose an image
              <input
                key={fileInputKey}
                type="file"
                accept="image/jpeg,image/png,image/webp"
                onChange={handlePosterFileSelect}
                required
              />
            </label>

            {posterFile && (
              <p className="upload-caption">
                {posterFile.name} · {(posterFile.size / 1024).toFixed(0)} KB
              </p>
            )}

            <div className="modal-actions">
              {posterMovie.posterUrl && (
                <button
                  className="outline-button danger-outline"
                  type="button"
                  onClick={() => setConfirmRemovePoster(true)}
                  disabled={busy}
                >
                  <ImageOff size={16} /> Remove poster
                </button>
              )}
              <button
                className="button button-primary"
                type="submit"
                disabled={busy || !posterFile}
              >
                <Upload size={16} />
                {busy ? 'Uploading…' : posterMovie.posterUrl ? 'Replace poster' : 'Upload poster'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {posterMovie && confirmRemovePoster && (
        <ConfirmModal
          title="Remove movie poster?"
          subtitle={posterMovie.title}
          message="This removes the stored poster image and updates your published movie catalog."
          confirmLabel="Yes, remove poster"
          danger
          busy={busy}
          error={posterError}
          onConfirm={executeDeletePoster}
          onCancel={() => setConfirmRemovePoster(false)}
        />
      )}

      {deleteTarget && (
        <ConfirmModal
          title="Delete movie?"
          subtitle={`Movie #${deleteTarget.id} · ${deleteTarget.title}`}
          message={`Delete “${deleteTarget.title}”? Movies with an uploaded poster or scheduled showtimes cannot be deleted until those items are removed.`}
          confirmLabel="Delete movie"
          danger
          busy={busy}
          error={deleteError}
          onConfirm={confirmDeleteMovie}
          onCancel={() => setDeleteTarget(null)}
        />
      )}
    </>
  );
}
