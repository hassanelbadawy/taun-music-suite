# TAUNMusic + TAUNCreator

Two small Spring Boot web apps that replace the old Swing music player:

- **TAUNCreator** (port 8081) is the creator side. You upload a song, fill in its
  metadata, and decide whether it is a draft or published.
- **TAUNMusic** (port 8080) is the listener side. It has the catalogue, search,
  playlists, and the streaming endpoint that makes seeking work.

They are two separate programs with two separate databases and two separate
folders of audio files. The only thing that crosses between them is one HTTP call
when a track is published.

---

## 1. Run it

You need Java 21 and Maven. Nothing else. No database server, no npm, no build
step for the pages.

Two terminals:

```bash
# terminal 1: the listener app
cd taun-music
mvn spring-boot:run

# terminal 2: the creator app
cd taun-creator
mvn spring-boot:run
```

Then open:

- http://localhost:8080 - TAUNMusic
- http://localhost:8081 - TAUNCreator

Both apps come up with demo data, so there is something on screen immediately:
three published tracks and one playlist in Music, four tracks in Creator (three
published, one draft). Press play in Music before you do anything else.

To start over, stop both apps and delete `taun-music/data` and
`taun-creator/data`. Each app creates its database and its file folder again on
the next start.

To run the tests:

```bash
cd taun-music && mvn test
cd taun-creator && mvn test
```

---

## 2. What was in the old repo, and what carried over

The old repository (`java-ui-musicplayer`, NetBeans Ant project, ~1,650 lines of
Java in 24 files) was a **Swing user interface with no engine behind it**. That is
worth knowing before you compare the two:

| Old file / part | What it actually did | Where it is now |
| --- | --- | --- |
| `Main.java` (226 lines) | Undecorated window, draggable title bar, sidebar with LIBRARY (Playlist, Artists, Albums, Songs) and DISCOVER (Store, Radio, For You, Browse), card panel that swaps the middle view | The sidebar and the view swap are now TAUNMusic's left column and the playlist / all songs views |
| `Music.java` | "Most Trending Music" list, 15 song names typed into the constructor | The track list in TAUNMusic, now loaded from the database instead of hardcoded |
| `Bottom.java` + `Play.java` | The bottom player bar: prev / play / next buttons, a slider set to a fixed 60 of 200, and two labels hardcoded to `01:05` and `03:35` | TAUNMusic's player bar, now wired to a real `<audio>` element, with real times from the file |
| `Model_Music` (no, name, time) | A display-only object with a number, a name and a duration string | The `TrackDto` classes, now backed by real rows |
| `ItemMusic.java` | One row of the list, with a "playing" colour state | One row in `static/app.js`, `.track-row.playing` in the CSS |
| `swing/Panel`, `Slider`, `ScrollBar`, `ModernScrollBarUI`, `ImageAvatar` | Custom-painted rounded panels, slider and scrollbar | Replaced by CSS. Same dark/rounded look, none of the custom painting |
| `form/Form_Artists`, `MostPopular`, `Profile` | Screens with placeholder content | Not rebuilt. They were static mockups, and the request was the player |
| `icon/*.png` (23 icons) | Sidebar, transport and status icons | Copied into both apps under `static/icons`. The prev / next / repeat / note icons you see are yours |
| `icon/test/*.jpg` (9 artist photos) | Sample artist images | Four of them are the demo cover art in `taun-music/src/main/resources/static/img` |
| `build.xml`, `nbproject/` | NetBeans Ant build | Maven, one `pom.xml` per app |

What the old app did **not** have, and what this version adds: any audio playback
at all (there is no `javax.sound`, no `Clip`, no player library anywhere in the old
source), any persistence, any upload, any search, any playlist logic, and any
server. The old code was the shape of the app. This is the app.

---

## 3. The one line between the two apps

```
   TAUNCreator (8081)                              TAUNMusic (8080)
   ------------------                              ----------------
   tracks table (drafts + published)               catalog_tracks table (published only)
   data/creator-files/*.mp3                        data/music-files/*.mp3
          |                                                ^
          |  1. POST /api/catalog/tracks                  |
          |     {title, artist, ..., downloadUrl}          |
          +-----------------------------------------------+
          |  2. Music GETs downloadUrl and saves its copy  |
          |<-----------------------------------------------+
          |  3. Music answers {"id": 4}                    |
          v                                                |
   remembers musicTrackId = 4                              |
```

Publishing, step by step:

1. In TAUNCreator you press **Publish**. `PublishingService` flips the row to
   `PUBLISHED` first, because the file endpoint only hands out published tracks.
2. `MusicClient` posts the metadata to Music, plus a URL Music can fetch the
   audio from.
3. `IngestController` in Music checks the shared key, downloads the file itself,
   checks the first bytes, stores its **own copy** and inserts a row.
4. Music answers with its own id. Creator saves that id on its row.
5. If step 2 or 3 fails, Creator puts the row back to `DRAFT` and shows you why.

Unpublishing runs the same path backwards: Music deletes its row and its file
first, and only then does Creator mark the track as a draft.

Because of that order, **a draft cannot appear in TAUNMusic**. There is no
`status` column in Music's database at all, and no code path that sends a draft.

Why the pull and not a push? Because after the publish, Music needs nothing from
Creator. It has its own file. Creator can be off and the track still streams. It
also means the two apps can live on two machines with no shared disk.

---

## 4. Read these files first, in this order

1. **`taun-music/src/main/java/com/taun/music/streaming/RangeParser.java`**
   The whole streaming idea in one small class, with the HTTP rules written out in
   the comments. Start here.
2. **`.../streaming/StreamController.java`**
   The three answers it can give (200, 206, 416) and the copy loop. The comments
   point at the classic bug: `Content-Length` must be the length of the range, not
   of the file.
3. **`taun-creator/src/main/java/com/taun/creator/media/AudioSniffer.java`**
   How you tell what a file really is, and how the duration is read out of an MP3
   frame header.
4. **`taun-creator/.../web/PublishingService.java`** then **`MusicClient.java`**
   The order of operations that keeps drafts out of Music, and the single HTTP call
   that crosses between the apps.
5. **`taun-music/.../web/IngestController.java`**
   The other side of that call: key check, fetch, check the bytes, store, upsert.
6. **Both `src/main/resources/schema.sql`**
   Two short files. Comparing them is the fastest way to see the split.
7. **`taun-music/src/main/resources/static/app.js`**
   `playTrack()` is the only line that matters for streaming: it sets the audio
   element's `src` and the browser does the rest.

---

## 5. What actually happens when you press play

The browser does not download the song. It asks for a piece of it.

```
GET /api/tracks/1/stream
Range: bytes=0-

HTTP/1.1 206 Partial Content
Accept-Ranges: bytes
Content-Type: audio/mpeg
Content-Range: bytes 0-288749/288750
Content-Length: 288750
```

`Accept-Ranges: bytes` tells the player it may ask for pieces. `Content-Range`
says exactly which bytes came back, out of how many. When you drag the seek bar,
the player asks for a range starting near the new position, and because the server
honours that range, playback starts there instead of from the beginning.

The panel at the bottom of TAUNMusic shows these requests live as you use the app.
It is a teaching aid: `RangeLog` keeps the last 20 in memory and the page polls
them.

Real output from this build, against the 288,750 byte demo track:

| Request | Answer |
| --- | --- |
| no `Range` header | `200`, `Content-Length: 288750` |
| `Range: bytes=1000-1999` | `206`, `Content-Range: bytes 1000-1999/288750`, 1,000 bytes |
| `Range: bytes=-500` | `206`, `Content-Range: bytes 288250-288749/288750`, 500 bytes |
| `Range: bytes=200000-` | `206`, `Content-Range: bytes 200000-288749/288750`, 88,750 bytes |
| `Range: bytes=99999999-` | `416`, `Content-Range: bytes */288750` |
| `HEAD` with `Range: bytes=0-99` | `206`, `Content-Length: 100`, no body |

You can run them yourself:

```bash
curl -i -H "Range: bytes=1000-1999" http://localhost:8080/api/tracks/1/stream
```

The bytes were checked byte for byte: the 1,000 bytes returned for
`bytes=1000-1999` are identical to bytes 1000 to 1999 of the full file.

Two simplifications, both marked in the code:

- A multi-range request (`bytes=0-99,200-299`) is answered with the whole file and
  a 200. Answering it properly means building a `multipart/byteranges` body, which
  no player in this project sends.
- `If-Range` is ignored. It only matters when files change while a player holds
  one open.

One thing that surprises people: on localhost the demo clips are so small that the
browser buffers the whole file on the first request, so seeking may not produce a
second range request. The first one is still a `206`. Use the `curl` calls above,
or a bigger file, to see a range request per seek.

---

## 6. Upload validation

Two rules, in `UploadService`:

1. **The bytes decide the type, not the name.** `AudioSniffer` reads the first
   bytes and matches them against the signatures of MP3, WAV, OGG, FLAC and M4A.
   A text file renamed to `.mp3` is refused.
2. **The name may not contradict the bytes.** If the content is MP3 and the name
   ends in `.txt`, that is refused too, with the extension it should have.

Plus the size limit: 20 MB, checked in the servlet config and again in
`UploadService` so you get a sentence rather than a container error page.

Real responses from this build:

| Upload | Answer |
| --- | --- |
| `fake.mp3` containing text | `That file is not audio we can play (MP3, WAV, OGG, FLAC or M4A).` |
| a real MP3 renamed `real.txt` | `The file is named .txt but its content is audio/mpeg. Rename it to .mp3 and upload again.` |
| a 21 MB file | `That file is over the 20 MB limit.` |

The stored file is renamed to a random UUID, so the name a user uploads never
becomes a path on disk.

---

## 7. What is deliberately not built

Each of these is a stub with a reason, not an oversight.

- **No accounts or login.** Anyone who can reach the port can publish. Adding users
  means sessions, a user table and permissions on every endpoint, which would
  bury the streaming code you asked to read.
- **A shared key instead of signed URLs.** Creator and Music share
  `taun.shared-key` in their `application.yml`. Music presents it when it fetches a
  file, and the file endpoint refuses without it. Real systems hand out a signed,
  short-lived URL instead. The key is here so you can see the handshake in plain
  code.
- **No artwork upload.** Music's demo rows carry a `cover_file`, and the files are
  in `static/img`. A track you publish gets a coloured tile with the artist's
  initial instead. Uploading an image and validating it is a second copy of the
  upload path, so it waits.
- **Duration only for MP3.** `AudioSniffer` reads the MP3 frame headers. WAV, OGG,
  FLAC and M4A are accepted and stored with `durationMs = 0`, and the browser
  reports the length when it loads the file. Parsing four more container formats is
  a lot of code for a number the browser already knows.
- **No transcoding, no HLS or DASH.** One file, one format, byte ranges. Adaptive
  streaming is a different project.
- **No pagination.** The catalogue loads whole. Fine for a demo, wrong for a real
  catalogue.
- **No delete in the Music UI.** Unpublishing happens on the Creator side, which is
  where the state belongs. Music's `DELETE /api/catalog/tracks/{id}` exists for
  Creator to call.
- **The range panel is in memory.** Restart Music and it is empty. It is a teaching
  aid, not an audit log.
- **Demo audio is generated, not real music.** The four clips are sine tones made
  with ffmpeg, 16 to 28 seconds, so the project works offline with nothing
  copyrighted in it. The titles and cover photos come from your old project.
- **The two demo seeds assume each other.** Creator's seed writes the Music ids 1,
  2 and 3 on its published rows, matching Music's own seed. It is demo data. A real
  publish always goes through the HTTP call.
- **H2 in a file, not a production database.** Swap the datasource URL for
  PostgreSQL and the schema still works, but nothing here is tuned for that.
- **`schema.sql`, not Flyway.** You can read the whole schema in one screen. Flyway
  earns its place when a schema starts changing.

---

## 8. If you want to change something

Small, self-contained changes that teach the most:

1. Add duration reading for WAV in `AudioSniffer`. The `fmt ` chunk holds the byte
   rate; the length is `dataSize / byteRate`.
2. Make the seek bar show the buffered part. `audio.buffered` gives you the ranges
   the browser already has, which is the same idea as `Content-Range` from the
   other side.
3. Add artwork upload to Creator and pass a second `downloadUrl` in the ingest
   call. You will have to decide what happens when the image is not an image.
4. Add pagination to `GET /api/tracks` with a page size and an offset, and see what
   breaks in the front end.
5. Add a third app that only reads the catalogue, and see how much of Music you can
   reuse. That is the point of splitting them.
