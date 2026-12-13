// TAUNMusic front end. No framework, no build step.
// The interesting part for the streaming lesson is playTrack(): it sets the <audio>
// element's src to /api/tracks/{id}/stream and the browser does the rest.

const audio = document.getElementById('audio');
const trackList = document.getElementById('track-list');
const playlistList = document.getElementById('playlist-list');
const playlistForm = document.getElementById('playlist-form');
const playlistName = document.getElementById('playlist-name');
const search = document.getElementById('search');
const count = document.getElementById('count');
const viewTitle = document.getElementById('view-title');
const npTitle = document.getElementById('np-title');
const npArtist = document.getElementById('np-artist');
const npCover = document.getElementById('np-cover');
const seek = document.getElementById('seek');
const timeCurrent = document.getElementById('time-current');
const timeTotal = document.getElementById('time-total');
const btnPlay = document.getElementById('btn-play');
const btnPrev = document.getElementById('btn-prev');
const btnNext = document.getElementById('btn-next');
const btnRepeat = document.getElementById('btn-repeat');
const rangeBody = document.getElementById('range-body');

const state = {
    tracks: [],
    playlists: [],
    playlistId: null,
    query: '',
    currentId: null,
    repeat: false
};

// ---------- helpers ----------

async function api(path, options) {
    const response = await fetch(path, options);
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(data.error || ('HTTP ' + response.status));
    }
    return data;
}

function formatTime(seconds) {
    if (!isFinite(seconds) || seconds < 0) return '0:00';
    const total = Math.floor(seconds);
    return Math.floor(total / 60) + ':' + String(total % 60).padStart(2, '0');
}

function escapeHtml(value) {
    return String(value == null ? '' : value)
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function toast(text) {
    let el = document.querySelector('.toast');
    if (!el) {
        el = document.createElement('div');
        el.className = 'toast';
        document.body.appendChild(el);
    }
    el.textContent = text;
    el.classList.add('show');
    clearTimeout(el._timer);
    el._timer = setTimeout(() => el.classList.remove('show'), 2400);
}

function currentPlaylist() {
    return state.playlists.find(p => p.id === state.playlistId) || null;
}

/** The rows on screen: all songs, or one playlist, filtered by the search box. */
function visibleTracks() {
    const playlist = currentPlaylist();
    const source = playlist ? playlist.tracks : state.tracks;
    const query = state.query.trim().toLowerCase();
    if (!query) return source;
    return source.filter(t =>
        (t.title || '').toLowerCase().includes(query) ||
        (t.artist || '').toLowerCase().includes(query) ||
        (t.album || '').toLowerCase().includes(query));
}

// ---------- rendering ----------

function renderTracks() {
    const tracks = visibleTracks();
    const playlist = currentPlaylist();

    viewTitle.textContent = playlist ? playlist.name : 'All songs';
    count.textContent = tracks.length + (tracks.length === 1 ? ' track' : ' tracks');

    if (tracks.length === 0) {
        trackList.innerHTML = '<p class="empty">'
            + (state.query ? 'Nothing matches that search.' : 'No published tracks yet. Publish one in TAUNCreator.')
            + '</p>';
        return;
    }

    trackList.innerHTML = tracks.map((track, index) => {
        const playing = track.id === state.currentId;
        const coverStyle = track.coverUrl ? `background-image:url('${track.coverUrl}')` : '';
        const initial = track.coverUrl ? '' : escapeHtml(track.artist.slice(0, 1).toUpperCase());
        return `
        <div class="track-row ${playing ? 'playing' : ''}" data-track="${track.id}">
            <div class="track-num">${index + 1}</div>
            <div class="track-id">
                <div class="cover" style="${coverStyle}">${initial}</div>
                <div class="track-text">
                    <div class="track-title">${escapeHtml(track.title)}</div>
                    <div class="track-sub">${escapeHtml(track.artist)}${track.genre ? ' · ' + escapeHtml(track.genre) : ''}</div>
                </div>
            </div>
            <div class="track-album">${escapeHtml(track.album || '')}${track.releaseYear ? ' · ' + track.releaseYear : ''}</div>
            <div class="track-time">${formatTime(track.durationMs / 1000)}</div>
            <button class="add-btn" data-add="${track.id}" title="Add to the selected playlist">+</button>
        </div>`;
    }).join('');
}

function renderPlaylists() {
    playlistList.innerHTML = state.playlists.map(playlist => `
        <button class="playlist-item ${playlist.id === state.playlistId ? 'active' : ''}" data-playlist="${playlist.id}">
            <span>${escapeHtml(playlist.name)}</span>
            <span class="n">${playlist.tracks.length}</span>
        </button>`).join('');
}

// ---------- data ----------

async function loadTracks() {
    state.tracks = await api('/api/tracks');
    renderTracks();
}

async function loadPlaylists() {
    state.playlists = await api('/api/playlists');
    renderPlaylists();
    renderTracks();
}

// ---------- playing ----------
//
// The whole streaming story from the browser side. We set src to the stream
// endpoint. The browser sends "Range: bytes=0-" with the request, our server
// answers 206 with the first chunk, and the audio starts before the file has
// finished downloading. Seeking makes it ask for a different range.

function playTrack(track) {
    if (state.currentId === track.id) {
        togglePlay();
        return;
    }

    state.currentId = track.id;
    audio.src = track.streamUrl;
    audio.play().catch(error => toast('The browser blocked playback: ' + error.message));

    npTitle.textContent = track.title;
    npArtist.textContent = track.artist + (track.album ? ' · ' + track.album : '');
    npCover.style.backgroundImage = track.coverUrl ? `url('${track.coverUrl}')` : '';
    timeTotal.textContent = formatTime(track.durationMs / 1000);
    seek.value = 0;
    timeCurrent.textContent = '0:00';
    renderTracks();
}

function togglePlay() {
    if (!state.currentId) {
        const first = visibleTracks()[0];
        if (first) playTrack(first);
        return;
    }
    if (audio.paused) {
        audio.play().catch(error => toast(error.message));
    } else {
        audio.pause();
    }
}

function step(direction) {
    const tracks = visibleTracks();
    if (tracks.length === 0) return;
    const index = tracks.findIndex(t => t.id === state.currentId);
    let next = index + direction;
    if (next < 0) next = tracks.length - 1;
    if (next >= tracks.length) next = state.repeat ? 0 : tracks.length - 1;
    playTrack(tracks[next]);
}

audio.addEventListener('loadedmetadata', () => {
    if (isFinite(audio.duration)) {
        timeTotal.textContent = formatTime(audio.duration);
    }
});

audio.addEventListener('timeupdate', () => {
    if (!isFinite(audio.duration) || audio.duration === 0) return;
    seek.value = String(Math.round((audio.currentTime / audio.duration) * 1000));
    timeCurrent.textContent = formatTime(audio.currentTime);
});

// The play button draws itself: a triangle while paused, two bars while playing.
audio.addEventListener('play', () => btnPlay.classList.add('playing'));
audio.addEventListener('pause', () => btnPlay.classList.remove('playing'));

audio.addEventListener('ended', () => {
    const tracks = visibleTracks();
    const index = tracks.findIndex(t => t.id === state.currentId);
    const isLast = index === tracks.length - 1;
    if (isLast && !state.repeat) {
        btnPlay.classList.remove('playing');
        return;
    }
    step(1);
});

// Dragging the bar sets currentTime. If that part of the file is not buffered,
// the browser asks the server for a range that starts there.
seek.addEventListener('input', () => {
    if (!isFinite(audio.duration)) return;
    audio.currentTime = (Number(seek.value) / 1000) * audio.duration;
});

btnPlay.addEventListener('click', togglePlay);
btnPrev.addEventListener('click', () => step(-1));
btnNext.addEventListener('click', () => step(1));
btnRepeat.addEventListener('click', () => {
    state.repeat = !state.repeat;
    btnRepeat.classList.toggle('repeat-on', state.repeat);
    toast(state.repeat ? 'Repeat all on' : 'Repeat all off');
});

// ---------- range panel ----------

function statusClass(status) {
    if (status === 206) return 'ok';
    if (status === 200) return '';
    return 'err';
}

function renderRanges(entries) {
    if (entries.length === 0) {
        rangeBody.innerHTML = '<tr><td colspan="5" class="empty">Nothing yet. Press play, then drag the seek bar.</td></tr>';
        return;
    }
    rangeBody.innerHTML = entries.map(entry => `
        <tr>
            <td>${escapeHtml(entry.at)}</td>
            <td>#${entry.trackId}</td>
            <td>${escapeHtml(entry.rangeHeader)}</td>
            <td class="${statusClass(entry.status)}">${entry.status}${entry.status === 206 ? ' Partial Content' : entry.status === 200 ? ' OK' : ''}</td>
            <td>${entry.bytes.toLocaleString()}</td>
        </tr>`).join('');
}

async function pollRanges() {
    try {
        renderRanges(await api('/api/debug/ranges'));
    } catch (error) {
        // a failed poll is not worth telling anyone about
    }
}

// ---------- events ----------

trackList.addEventListener('click', event => {
    const addButton = event.target.closest('[data-add]');
    if (addButton) {
        event.stopPropagation();
        const trackId = Number(addButton.getAttribute('data-add'));
        const playlist = currentPlaylist();
        if (!playlist) {
            toast('Pick a playlist on the left first, or make one.');
            return;
        }
        api(`/api/playlists/${playlist.id}/tracks/${trackId}`, { method: 'POST' })
            .then(() => loadPlaylists())
            .then(() => toast('Added to ' + playlist.name))
            .catch(error => toast(error.message));
        return;
    }

    const row = event.target.closest('[data-track]');
    if (!row) return;
    const trackId = Number(row.getAttribute('data-track'));
    const track = visibleTracks().find(t => t.id === trackId) || state.tracks.find(t => t.id === trackId);
    if (track) playTrack(track);
});

playlistList.addEventListener('click', event => {
    const button = event.target.closest('[data-playlist]');
    if (!button) return;
    state.playlistId = Number(button.getAttribute('data-playlist'));
    renderPlaylists();
    renderTracks();
});

document.getElementById('nav-all').addEventListener('click', () => {
    state.playlistId = null;
    renderPlaylists();
    renderTracks();
});

playlistForm.addEventListener('submit', async event => {
    event.preventDefault();
    const name = playlistName.value.trim();
    if (!name) return;
    try {
        const playlist = await api('/api/playlists', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ name })
        });
        playlistName.value = '';
        state.playlistId = playlist.id;
        await loadPlaylists();
        toast('Playlist "' + playlist.name + '" created');
    } catch (error) {
        toast(error.message);
    }
});

let searchTimer;
search.addEventListener('input', () => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => {
        state.query = search.value;
        renderTracks();
    }, 120);
});

// ---------- start ----------

Promise.all([loadTracks(), loadPlaylists()]).catch(error => {
    trackList.innerHTML = '<p class="empty">Could not load the catalogue: ' + escapeHtml(error.message) + '</p>';
});

pollRanges();
setInterval(pollRanges, 1500);
