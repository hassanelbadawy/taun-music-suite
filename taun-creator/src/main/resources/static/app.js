// TAUNCreator front end. No framework, no build step: the browser runs this file as it is.

const form = document.getElementById('upload-form');
const message = document.getElementById('message');
const list = document.getElementById('track-list');
const counts = document.getElementById('counts');
const fileInput = document.getElementById('file');
const fileNote = document.getElementById('file-note');
const buttons = [document.getElementById('save-draft'), document.getElementById('save-publish')];

function showMessage(text, kind) {
    message.textContent = text;
    message.className = 'message ' + (kind || '');
    message.hidden = false;
}

function clearMessage() {
    message.hidden = true;
}

async function api(path, options) {
    const response = await fetch(path, options);
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(data.error || ('HTTP ' + response.status));
    }
    return data;
}

function formatDuration(ms) {
    if (!ms) return '--:--';
    const total = Math.round(ms / 1000);
    return Math.floor(total / 60) + ':' + String(total % 60).padStart(2, '0');
}

function formatSize(bytes) {
    return (bytes / (1024 * 1024)).toFixed(1) + ' MB';
}

function escapeHtml(value) {
    return String(value == null ? '' : value)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function render(tracks) {
    const published = tracks.filter(t => t.status === 'PUBLISHED').length;
    counts.textContent = tracks.length + ' tracks · ' + published + ' published · ' + (tracks.length - published) + ' draft';

    if (tracks.length === 0) {
        list.innerHTML = '<p class="empty">Nothing here yet. Upload a song on the left.</p>';
        return;
    }

    list.innerHTML = tracks.map(track => {
        const state = track.status.toLowerCase();
        const publishControls = track.status === 'PUBLISHED'
            ? `<button class="btn ghost" data-unpublish="${track.id}">Unpublish</button>`
            : `<button class="btn primary" data-publish="${track.id}">Publish</button>`;
        const musicNote = track.status === 'PUBLISHED' && track.musicTrackId
            ? ` · TAUNMusic #${track.musicTrackId}` : '';
        return `
        <article class="track ${state}">
            <div>
                <div class="track-title">${escapeHtml(track.title)}</div>
                <div class="track-artist">${escapeHtml(track.artist)}${track.album ? ' — ' + escapeHtml(track.album) : ''}${track.releaseYear ? ' · ' + track.releaseYear : ''}</div>
                <div class="track-meta">${escapeHtml(track.originalFilename)} · ${track.contentType} · ${formatSize(track.sizeBytes)} · ${formatDuration(track.durationMs)}${musicNote}</div>
            </div>
            <span class="badge ${state}">${track.status}</span>
            <div class="track-actions">${publishControls}</div>
        </article>`;
    }).join('');
}

async function load() {
    try {
        render(await api('/api/tracks'));
    } catch (error) {
        showMessage('Could not load the track list: ' + error.message, 'error');
    }
}

form.addEventListener('submit', async (event) => {
    event.preventDefault();
    clearMessage();

    const publish = event.submitter && event.submitter.value === 'true';
    const data = new FormData(form);
    data.set('publish', publish ? 'true' : 'false');

    buttons.forEach(button => { button.disabled = true; });
    showMessage(publish ? 'Uploading and publishing...' : 'Uploading...', '');

    try {
        const track = await api('/api/tracks', { method: 'POST', body: data });
        showMessage(publish
            ? `"${track.title}" is published. TAUNMusic fetched its own copy (track #${track.musicTrackId}).`
            : `"${track.title}" saved as a draft. TAUNMusic cannot see it.`, 'ok');
        form.reset();
        fileNote.textContent = 'No file chosen.';
        await load();
    } catch (error) {
        showMessage(error.message, 'error');
    } finally {
        buttons.forEach(button => { button.disabled = false; });
    }
});

list.addEventListener('click', async (event) => {
    const publishId = event.target.getAttribute('data-publish');
    const unpublishId = event.target.getAttribute('data-unpublish');
    if (!publishId && !unpublishId) return;

    const button = event.target;
    button.disabled = true;
    clearMessage();

    try {
        if (publishId) {
            const track = await api(`/api/tracks/${publishId}/publish`, { method: 'POST' });
            showMessage(`Published "${track.title}" as TAUNMusic #${track.musicTrackId}.`, 'ok');
        } else {
            const track = await api(`/api/tracks/${unpublishId}/unpublish`, { method: 'POST' });
            showMessage(`"${track.title}" is back to draft and removed from TAUNMusic.`, 'ok');
        }
        await load();
    } catch (error) {
        showMessage(error.message, 'error');
        button.disabled = false;
    }
});

fileInput.addEventListener('change', () => {
    const file = fileInput.files[0];
    fileNote.textContent = file ? file.name + ' · ' + formatSize(file.size) : 'No file chosen.';
});

load();
