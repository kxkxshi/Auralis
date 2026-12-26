"use strict";

const {
  EFFECTS,
  FEATURES,
  THEMES,
  MAX_ANNOUNCEMENT_LENGTH,
  MAX_MAINTENANCE_LENGTH,
  MAX_NOTE_LENGTH,
  MAX_PICKS,
  MAX_UPDATE_NOTES_LENGTH,
} = require("./config");

const MAX_ROWS = 500;

const labelFormat = new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", day: "numeric", month: "short" });
const labelOf = (day) => labelFormat.format(new Date(`${day}T00:00:00Z`));
const timeFormat = new Intl.DateTimeFormat("en-GB", { timeZone: "Asia/Kolkata", day: "numeric", month: "short", hour: "numeric", minute: "2-digit", hour12: true });
const count = (number, noun) => `${number} ${noun}${number === 1 ? "" : "s"}`;
const escapeHtml = (text) => text.replace(/[&<>"']/g, (character) => `&#${character.charCodeAt(0)};`);

function formatDuration(seconds) {
  const minutes = Math.floor(seconds / 60);
  const hours = Math.floor(minutes / 60);
  return hours ? `${hours} h ${minutes % 60} min` : `${minutes} min`;
}

function pageOf(body) {
  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex">
<meta name="theme-color" content="#0D0A0C">
<link rel="icon" href="/Auralis.png">
<title>Auralis admin</title>
<style>
* { box-sizing: border-box; }
body {
  color-scheme: dark; margin: 0 auto; max-width: 640px; min-height: 100vh; padding: 32px 16px;
  background: #0D0A0C; color: #EAE0E3; font: 16px/1.5 Raleway, system-ui, sans-serif;
}
h1 { margin: 0 0 24px; font-size: 24px; line-height: 1.3; }
h2, h3 { margin: 0 0 4px; font-size: 16px; }
p { margin: 0; color: #D4C2C7; }
.card { background: #1A1417; border: 1px solid #4A383C; border-radius: 16px; padding: 16px; }
.tiles { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin-bottom: 12px; }
.tiles .card { padding: 12px; }
.tiles p { font-size: 13px; white-space: nowrap; }
.tiles strong { display: block; font-size: 28px; line-height: 1.2; font-weight: 600; }
.totals { grid-template-columns: repeat(2, 1fr); }
.section { margin-bottom: 12px; }
.chart { display: flex; height: 160px; margin-top: 40px; border-bottom: 1px solid #4A383C; }
.wish .feature { border: 0; padding: 0 0 12px; }
.wish .current { margin-bottom: 8px; }
.check { display: flex; align-items: center; gap: 12px; }
.check input { width: 24px; height: 24px; }
.day { position: relative; flex: 1; display: flex; align-items: flex-end; padding: 0 1px; outline: none; }
.bar { width: 100%; background: #B58530; border-radius: 4px 4px 0 0; }
.day:hover .bar, .day:focus .bar { background: #E8C17A; }
.tip {
  display: none; position: absolute; bottom: calc(100% + 4px); left: 50%; transform: translateX(-50%);
  padding: 4px 8px; border-radius: 8px; background: #382D32; font-size: 13px; white-space: nowrap; pointer-events: none;
}
.day:hover .tip, .day:focus .tip { display: block; }
.day:nth-child(-n+5) .tip { left: 0; transform: none; }
.day:nth-last-child(-n+5) .tip { left: auto; right: 0; transform: none; }
.axis { display: flex; justify-content: space-between; margin-top: 4px; font-size: 13px; color: #D4C2C7; }
details { margin-top: 16px; }
summary { cursor: pointer; color: #E8C17A; padding: 8px 0; }
table { width: 100%; border-collapse: collapse; font-variant-numeric: tabular-nums; }
th, td { padding: 6px 0; border-bottom: 1px solid #2C2327; text-align: left; font-weight: 400; }
td { text-align: right; }
thead th { color: #D4C2C7; font-size: 13px; }
th + th { text-align: right; }
.note { margin-top: 16px; font-size: 13px; }
form { display: grid; gap: 12px; }
p + form, p + .wish, .feature + form { margin-top: 12px; }
.login { max-width: 360px; }
input, select, textarea, button { width: 100%; padding: 14px 16px; border-radius: 12px; font: inherit; }
input, select, textarea { background: #1A1417; color: inherit; border: 1px solid #A38B8E; }
textarea { resize: vertical; }
button { background: #E8C17A; color: #271900; border: 0; font-weight: 700; }
.quiet { background: none; color: #E8C17A; border: 1px solid #A38B8E; }
.current { margin: 8px 0 12px; padding: 12px; border-radius: 12px; background: #2C2327; color: #EAE0E3; white-space: pre-wrap; overflow-wrap: anywhere; }
.current + form { margin-bottom: 16px; }
.feature { display: flex; align-items: center; gap: 12px; padding: 8px 0; border-top: 1px solid #2C2327; }
.feature span { flex: 1; }
.feature small { display: block; color: #D4C2C7; }
.feature button { width: auto; padding: 10px 16px; }
.feature span { overflow-wrap: anywhere; }
.stack { max-height: 320px; overflow: auto; margin: 0 0 12px; padding: 12px; border-radius: 12px; background: #0D0A0C; font-size: 12px; }
.themes { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 12px; margin-top: 12px; }
.theme { padding: 12px; border-radius: 12px; border: 1px solid; }
.dots { display: flex; gap: 6px; }
.dots i { width: 20px; height: 20px; border-radius: 50%; border: 1px solid #FFFFFF55; }
.colors { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; }
input[type="color"] { height: 48px; padding: 4px; }
.alert { margin-bottom: 12px; padding: 12px; border-radius: 12px; background: #5C0125; color: #FFD9DF; }
</style>
</head>
<body>
<h1>Auralis admin</h1>
${body}
</body>
</html>
`;
}

function loginPage(message) {
  return pageOf(`<form class="login" method="post" action="/admin">
<label for="password">Password</label>
<input id="password" name="password" type="password" autocomplete="current-password" required autofocus>
<button>Open admin page</button>
<p role="alert">${message}</p>
</form>`);
}

const hourLabel = (hour) => `${hour % 12 || 12} ${hour < 12 ? "am" : "pm"}`;

/** Bars with a label that shows on touch, and the same numbers as a table. */
function barsOf(items, start, end) {
  const most = Math.max(...items.map((item) => item.value)) || 1;
  const bars = items
    .map(({ value, label }) => `<div class="day" tabindex="0" aria-label="${label}"><div class="bar" style="height:${(value / most) * 100}%"></div><span class="tip">${label}</span></div>`)
    .join("");
  return `<div class="chart">${bars}</div>
<div class="axis">${[].concat(start, end).map((label) => `<span>${label}</span>`).join("")}</div>`;
}

function hoursOf(hours) {
  const average = (value) => (value >= 10 || Number.isInteger(value) ? Math.round(value) : value.toFixed(1));
  const busiest = Math.max(...hours);
  const peak = hours.indexOf(busiest);
  const items = hours.map((value, hour) => ({ value, label: `${hourLabel(hour)}: ${average(value)} ${average(value) === 1 ? "user" : "users"}` }));
  const rows = hours.map((value, hour) => `<tr><th scope="row">${hourLabel(hour)} to ${hourLabel((hour + 1) % 24)}</th><td>${average(value)}</td></tr>`).join("");
  return `<div class="card section">
<h2>Peak hours</h2>
<p>${busiest ? `Busiest from ${hourLabel(peak)} to ${hourLabel((peak + 1) % 24)}. ` : ""}Average users in each hour, last 30 days</p>
${barsOf(items, ["12 am", "6 am", "12 pm", "6 pm"], "11 pm")}
<details><summary>Show as a table</summary><table>${rows}</table></details>
</div>`;
}

function wishesOf(wishes) {
  if (!wishes.length) return "";
  const items = wishes.map(({ id, name, text, at }) => `<div class="wish"><p class="current">${escapeHtml(text)}</p>
<form class="feature" method="post" action="/admin/wish/remove"><span>${escapeHtml(name || "Someone")}<small>${timeFormat.format(at)}</small></span><input type="hidden" name="id" value="${id}"><button class="quiet">Remove</button></form></div>`).join("");
  return `<div class="card section">
<h2>Wishes (${wishes.length})</h2>
${items}
</div>`;
}

function feedbackOf(feedback) {
  const items = feedback.map(({ id, kind, name, text, version, model, at }) => `<div class="wish"><p class="current">${escapeHtml(text)}</p>
<form class="feature" method="post" action="/admin/feedback/remove"><span>${kind === "idea" ? "Idea" : "Problem"} from ${escapeHtml(name || "someone")}<small>${timeFormat.format(at)}, version ${escapeHtml(version)}${model ? `, ${escapeHtml(model)}` : ""}</small></span><input type="hidden" name="id" value="${id}"><button class="quiet">Remove</button></form></div>`).join("");
  return `<div class="card section">
<h2>Feedback (${feedback.length})</h2>
${items || "<p>Ideas and problems that people send from the app's settings arrive here.</p>"}
</div>`;
}

function crashesOf(crashes) {
  const items = crashes.map(({ id, error, place, stack, count: times, lastAt, versions, phones }) => `<div class="wish"><form class="feature" method="post" action="/admin/crash/remove"><span>${escapeHtml(error)}${place ? ` in ${escapeHtml(place)}` : ""}<small>${count(times, "time")}, last on ${timeFormat.format(lastAt)}, version ${escapeHtml(versions.join(", "))}</small><small>${escapeHtml(phones.join("; "))}</small></span><input type="hidden" name="id" value="${id}"><button class="quiet">Remove</button></form>
<details><summary>Show the details</summary><pre class="stack">${escapeHtml(stack)}</pre></details></div>`).join("");
  return `<div class="card section">
<h2>Crash reports (${crashes.length})</h2>
<p>The same crash on many phones is shown once. Remove it after it is fixed, and it comes back if it happens again.</p>
${items}
</div>`;
}

function roomsOf({ rooms, people }) {
  return `<div class="card section">
<h2>Listen Together right now</h2>
<p>${rooms ? `${count(rooms, "room")} with ${people} ${people === 1 ? "person" : "people"} in total` : "No rooms are running"}. Rooms on the same Wi-Fi don't go through the server, so they aren't counted.</p>
</div>`;
}

const songName = ({ id, title, artist }) => (title ? `${title}${artist ? ` by ${artist}` : ""}` : `Song ${id}`);

function songOfDayOf(song, today) {
  const current = song
    ? `<p>On now:</p>
<p class="current">${escapeHtml(songName(song))}${song.note ? `\n${escapeHtml(song.note)}` : ""}
Up to and including ${dateLabel(song.expiresAtMs)}</p>
<form method="post" action="/admin/song/remove"><button class="quiet">Take it off</button></form>`
    : "";
  return `<div class="card section">
<h2>Song of the Day</h2>
<p>One song on everyone's home screen. Phones show it the next time the app is opened.</p>
${current}
<form method="post" action="/admin/song">
<label>Link from YouTube Music or YouTube<input name="link" inputmode="url" required></label>
<label>A few words about it (optional)<input name="note" maxlength="${MAX_NOTE_LENGTH}"></label>
<label>Last day<input type="date" name="lastDay" value="${today}" min="${today}" required></label>
<button>Show it to everyone</button>
</form>
</div>`;
}

function picksOf(picks) {
  const button = (action, id, label, name) =>
    `<form method="post" action="/admin/picks/${action}"><input type="hidden" name="id" value="${id}"><button class="quiet" aria-label="${label} ${escapeHtml(name)}">${label}</button></form>`;
  const rows = picks.map((song, i) => {
    const name = songName(song);
    return `<div class="feature"><span>${i + 1}. ${escapeHtml(name)}</span>${i ? button("up", song.id, "Up", name) : ""}${button("remove", song.id, "Remove", name)}</div>`;
  }).join("");
  return `<div class="card section">
<h2>Pradeep's Picks (${picks.length})</h2>
<p>A playlist on everyone's home screen. It shows as long as there is a song in it.</p>
${rows}
<form method="post" action="/admin/picks">
<label>Add songs by their links, one on each line<textarea name="links" rows="4" required></textarea></label>
<button>Add to the list</button>
<p>Up to ${MAX_PICKS} songs.</p>
</form>
</div>`;
}

function maintenanceOf(maintenance) {
  const current = maintenance
    ? `<p>Showing until ${timeFormat.format(maintenance.expiresAtMs)}:</p>
<p class="current">${escapeHtml(maintenance.text)}</p>
<form method="post" action="/admin/maintenance/remove"><button class="quiet">Everything works again</button></form>`
    : "";
  return `<div class="card section">
<h2>Maintenance message</h2>
<p>Shows on the home screen and in place of an error when a song doesn't play.</p>
${current}
<form method="post" action="/admin/maintenance">
<label>Message<textarea name="text" rows="2" maxlength="${MAX_MAINTENANCE_LENGTH}" required>We're fixing something. Please try again in a while.</textarea></label>
<label>Take it off by itself after<select name="hours"><option value="1">1 hour</option><option value="6" selected>6 hours</option><option value="24">1 day</option><option value="72">3 days</option></select></label>
<button>Show it to everyone</button>
</form>
</div>`;
}

/** A moment the way a date and time field wants it, in India. */
const fieldTime = (ms) => new Date(ms + 5.5 * 60 * 60 * 1000).toISOString().slice(0, 16);

function updateOf(update, requiredVersion, latest) {
  if (!latest) return '<div class="card section"><h2>Update pop-up</h2><p>GitHub can\'t be reached right now.</p></div>';
  const name = escapeHtml(latest.versionName);
  // Settings for an older version no longer do anything.
  const current = update?.versionCode === latest.versionCode ? update : null;
  const when = current?.hidden ? "never" : current?.showFromMs ? "later" : "now";
  const option = (value, label) => `<option value="${value}"${when === value ? " selected" : ""}>${label}</option>`;
  const isRequired = requiredVersion?.versionCode === latest.versionCode;
  const state = requiredVersion
    ? `Everyone needs version ${escapeHtml(requiredVersion.versionName)} or newer`
    : "People can choose Later";
  const requiredButton = (on, label) =>
    `<form method="post" action="/admin/update/required"><input type="hidden" name="on" value="${on}"><button class="quiet">${label}</button></form>`;
  return `<div class="card section">
<h2>Update pop-up for version ${name}</h2>
<p>Phones that have version 1.3 or newer follow this. Older ones always show the normal pop-up.</p>
<form method="post" action="/admin/update">
<label>What's new, one point on each line<textarea name="notes" rows="4" maxlength="${MAX_UPDATE_NOTES_LENGTH}">${escapeHtml(current?.notes || latest.notes)}</textarea></label>
<label>When it appears<select name="when">${option("now", "Right away")}${option("later", "From the date and time below")}${option("never", "Not at all")}</select></label>
<label>Date and time in India<input type="datetime-local" name="showFrom" value="${current?.showFromMs ? fieldTime(current.showFromMs) : ""}"></label>
<button>Save the pop-up</button>
</form>
${current ? '<form method="post" action="/admin/update/remove"><button class="quiet">Back to normal</button></form>' : ""}
<div class="feature"><span>Compulsory update<small>${state}</small></span>${isRequired ? "" : requiredButton(1, `Make ${name} compulsory`)}${requiredVersion ? requiredButton(0, "Stop") : ""}</div>
</div>`;
}

function chartOf(days) {
  const most = Math.max(...days.map((day) => day.users));
  const items = days.map(({ day, users }) => ({ value: users, label: `${labelOf(day)}: ${count(users, "user")}` }));
  const rows = days
    .toReversed()
    .map(({ day, users }) => `<tr><th scope="row">${labelOf(day)}</th><td>${users}</td></tr>`)
    .join("");
  return `<div class="card section">
<h2>Active users each day</h2>
<p>Highest day: ${most}</p>
${barsOf(items, labelOf(days[0].day), "Today")}
<details><summary>Show as a table</summary><table>${rows}</table></details>
</div>`;
}

function usersOf(users, today) {
  if (!users.length) return '<div class="card"><h2>Listening time by user</h2><p>No users yet.</p></div>';
  const rows = users
    .toSorted((a, b) => b.listenedSeconds - a.listenedSeconds || a.number - b.number)
    .slice(0, MAX_ROWS)
    .map(({ number, listenedSeconds, lastDay }) =>
      `<tr><th scope="row">User ${number}</th><td>${formatDuration(listenedSeconds)}</td><td>${lastDay === today ? "Today" : labelOf(lastDay)}</td></tr>`)
    .join("");
  const more = users.length > MAX_ROWS ? `<p class="note">Showing the ${MAX_ROWS} who listened most.</p>` : "";
  return `<div class="card">
<h2>Listening time by user</h2>
<table><thead><tr><th scope="col">User</th><th scope="col">Listened</th><th scope="col">Last active</th></tr></thead><tbody>${rows}</tbody></table>
${more}</div>`;
}

function versionsOf(users) {
  if (!users.length) return "";
  const byVersion = Map.groupBy(users, (user) => user.version);
  const rows = [...byVersion]
    .toSorted(([a], [b]) => b.localeCompare(a, "en", { numeric: true }))
    .map(([version, { length }]) => `<tr><th scope="row">${escapeHtml(version)}</th><td>${length}</td></tr>`)
    .join("");
  return `<div class="card section">
<h2>Versions in use</h2>
<table><thead><tr><th scope="col">Version</th><th scope="col">Users in the last 30 days</th></tr></thead><tbody>${rows}</tbody></table>
</div>`;
}

function announcementOf(announcement) {
  const current = announcement
    ? `<p>Showing now:</p>
<p class="current">${escapeHtml(announcement.text)}</p>
<form method="post" action="/admin/announcement/remove"><button class="quiet">Stop showing it</button></form>`
    : "";
  return `<div class="card section">
<h2>Announcement</h2>
${current}
<form method="post" action="/admin/announcement">
<label for="text">${announcement ? "Replace it with" : "Everyone sees this once when they open the app"}</label>
<textarea id="text" name="text" rows="3" maxlength="${MAX_ANNOUNCEMENT_LENGTH}" required></textarea>
<label for="days">Keep showing it to people who open the app within</label>
<select id="days" name="days"><option value="1">1 day</option><option value="3">3 days</option><option value="7" selected>7 days</option><option value="30">30 days</option></select>
<label class="check"><input type="checkbox" name="wishes" value="1">Add a button to send me a wish</label>
<button>Send to everyone</button>
</form>
</div>`;
}

/** The next time that month and day come around, on or after [today]. */
function nextDate(monthAndDay, today) {
  const year = Number(today.slice(0, 4));
  const date = `${year}-${monthAndDay}`;
  return date >= today ? date : `${year + 1}-${monthAndDay}`;
}

function dateLabel(expiresAtMs) {
  // A theme ends at midnight, so the moment before is still on its last day.
  return new Intl.DateTimeFormat("en-GB", { timeZone: "Asia/Kolkata", day: "numeric", month: "long" }).format(expiresAtMs - 1);
}

function themesOf(theme, today) {
  const current = theme
    ? `<p>On now:</p>
<p class="current">${escapeHtml(theme.name)}, up to and including ${dateLabel(theme.expiresAtMs)}</p>
<form method="post" action="/admin/theme/remove"><button class="quiet">Turn it off</button></form>`
    : "";
  const ready = THEMES.map((option) => `<form class="theme" style="background:${option.neutral};border-color:${option.primary}" method="post" action="/admin/theme">
<h3>${option.name}</h3>
<span class="dots"><i style="background:${option.primary}"></i><i style="background:${option.secondary}"></i><i style="background:${option.tertiary}"></i></span>
<input type="hidden" name="id" value="${option.id}">
<label>Last day<input type="date" name="lastDay" value="${nextDate(option.lastDay, today)}" min="${today}" required></label>
<button>Turn on for everyone</button>
</form>`).join("");
  const effects = EFFECTS.map(({ id, name }) => `<option value="${id}">${name}</option>`).join("");
  const color = (key, label, value) => `<label>${label}<input type="color" name="${key}" value="${value}"></label>`;
  return `<div class="card section">
<h2>Special themes</h2>
<p>Phones change the next time the app is opened, and change back by themselves after the last day.</p>
${current}
<div class="themes">${ready}</div>
<details><summary>Make your own</summary>
<form method="post" action="/admin/theme">
<label>Name<input name="name" maxlength="30" required></label>
<div class="colors">
${color("primary", "Buttons", "#e9c46a")}
${color("neutral", "Background", "#14532d")}
${color("secondary", "Second colour", "#c8102e")}
${color("tertiary", "Third colour", "#2e8b57")}
</div>
<label>Effect<select name="effect">${effects}</select></label>
<label>Last day<input type="date" name="lastDay" min="${today}" required></label>
<button>Turn on for everyone</button>
</form>
</details>
</div>`;
}

function featuresOf(disabledFeatures) {
  const rows = FEATURES.map(({ id, name }) => {
    const isOn = !disabledFeatures.includes(id);
    return `<form class="feature" method="post" action="/admin/feature">
<span>${name}<small>${isOn ? "On" : "Off for everyone"}</small></span>
<input type="hidden" name="id" value="${id}"><input type="hidden" name="on" value="${isOn ? 0 : 1}">
<button${isOn ? ' class="quiet"' : ""} aria-label="Turn ${isOn ? "off" : "on"} ${name}">Turn ${isOn ? "off" : "on"}</button>
</form>`;
  }).join("");
  return `<div class="card section">
<h2>Feature switches</h2>
<p>Phones follow a change the next time the app is opened.</p>
${rows}
</div>`;
}

function adminPage({ online, days, hours, users, downloads, config, latest, rooms, wishes, feedback, crashes, message }) {
  const activeSince = (day) => users.filter((user) => user.lastDay >= day).length;
  const listened = users.reduce((sum, user) => sum + user.listenedSeconds, 0);
  return pageOf(`${message ? `<p class="alert" role="alert">${message}</p>` : ""}
<div class="tiles totals">
<div class="card"><p>Downloads</p><strong>${downloads ? downloads.counted : "–"}</strong><p>${downloads ? `(${downloads.total} in total)` : "GitHub can't be reached"}</p></div>
<div class="card"><p>Users so far</p><strong>${users.length}</strong><p>on version 1.2 or newer</p></div>
<div class="card"><p>Online right now</p><strong>${online}</strong><p>open or playing music</p></div>
<div class="card"><p>Total listening time</p><strong>${formatDuration(listened)}</strong><p>all users together</p></div>
</div>
<div class="tiles">
<div class="card"><p>Active today</p><strong>${days.at(-1).users}</strong></div>
<div class="card"><p>Last 7 days</p><strong>${activeSince(days.at(-7).day)}</strong></div>
<div class="card"><p>Last 30 days</p><strong>${activeSince(days[0].day)}</strong></div>
</div>
${roomsOf(rooms)}
${wishesOf(wishes)}
${feedbackOf(feedback)}
${crashesOf(crashes)}
${chartOf(days)}
${hoursOf(hours)}
${versionsOf(users.filter((user) => user.lastDay >= days[0].day))}
${songOfDayOf(config.songOfDay, days.at(-1).day)}
${picksOf(config.picks)}
${announcementOf(config.announcement)}
${maintenanceOf(config.maintenance)}
${updateOf(config.update, config.requiredVersion, latest)}
${themesOf(config.theme, days.at(-1).day)}
${featuresOf(config.disabledFeatures)}
${usersOf(users, days.at(-1).day)}
<p class="note">Each user is one phone. Reinstalling the app starts a new user. Phones check in every few minutes while Auralis is open or playing. Days start at midnight, India time.</p>`);
}

module.exports = { adminPage, loginPage, pageOf };
