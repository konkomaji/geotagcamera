<?php
/**
 * GeoTag Camera report conversations, app side.
 *
 * The app POSTs JSON (never a query string, so tokens stay out of server logs):
 *   {"action": "get", "threads": [{"id": "...", "token": "..."}, ...]}   up to 20
 *       -> {"ok": true, "threads": [{"id", "status", "messages": [{"from", "text", "at"}]}
 *                                   or {"id", "gone": true}]}
 *   {"action": "reply", "id": "...", "token": "...", "message": "..."}
 *       -> {"ok": true, "thread": {...}}  and the developer gets an email.
 *
 * Only the app that sent a report has its token (returned once by report.php),
 * so a thread can't be read or written by anyone else. "gone" covers an unknown
 * id, a wrong token and an expired report alike, so ids can't be probed.
 * Same client checks as report.php: app User-Agent plus X-GeoTag-Client, whose
 * CORS preflight is never approved, so web pages can't call this from a browser.
 */
declare(strict_types=1);

ini_set('display_errors', '0');
error_reporting(E_ALL);

const FALLBACK_TO     = 'konkomaji@gmail.com';
const FROM_EMAIL      = 'hello@konkomaji.com';
const MAX_BODY        = 20000;
const MAX_THREADS     = 20;
const GET_PER_HOUR    = 60;
const REPLY_PER_HOUR  = 10;
const REPLY_PER_DAY   = 30;
const REPLY_GLOBAL    = 300;

header('Content-Type: application/json; charset=utf-8');
header('X-Content-Type-Options: nosniff');
header('Cache-Control: no-store');

function reply(int $code, array $body): void {
    http_response_code($code);
    echo json_encode($body, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE);
    exit;
}

require __DIR__ . '/mailer.php';
require __DIR__ . '/thread-lib.php';

if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') reply(405, ['ok' => false, 'error' => 'POST only']);
if (($_SERVER['HTTP_X_GEOTAG_CLIENT'] ?? '') !== '1' || !str_starts_with($_SERVER['HTTP_USER_AGENT'] ?? '', 'GeoTagCamera/')) {
    reply(403, ['ok' => false, 'error' => 'Only the GeoTag Camera app can use this']);
}
$raw = (string)file_get_contents('php://input', false, null, 0, MAX_BODY + 1);
if (strlen($raw) > MAX_BODY) reply(413, ['ok' => false, 'error' => 'Message too long']);
$in = json_decode($raw, true);
if (!is_array($in)) reply(400, ['ok' => false, 'error' => 'Bad request']);

$data = report_data_dir();
$key = client_key(data_salt($data));
$action = $in['action'] ?? '';

/** The thread for an id+token pair, or null for anything that doesn't check out. */
function open_thread(string $data, $id, $token): ?string {
    if (!is_string($id) || !is_string($token)) return null;
    $dir = report_path($data, $id);
    if ($dir === null || !is_file("$dir/thread.json")) return null;
    return thread_token_ok(thread_read($dir), $token) ? $dir : null;
}

if ($action === 'get') {
    if (!hit("$data/rate/$key-tg", 3600, GET_PER_HOUR)) reply(429, ['ok' => false, 'error' => 'Checking too often, try again later']);
    $asked = is_array($in['threads'] ?? null) ? array_slice($in['threads'], 0, MAX_THREADS) : [];
    $out = [];
    foreach ($asked as $q) {
        if (!is_array($q)) continue;
        $id = $q['id'] ?? '';
        $dir = open_thread($data, $id, $q['token'] ?? '');
        $out[] = $dir === null ? ['id' => is_string($id) ? mb_substr($id, 0, 40) : '', 'gone' => true] : thread_public($id, thread_read($dir));
    }
    reply(200, ['ok' => true, 'threads' => $out]);
}

if ($action === 'reply') {
    $id = $in['id'] ?? '';
    $dir = open_thread($data, $id, $in['token'] ?? '');
    if ($dir === null) reply(404, ['ok' => false, 'error' => 'This conversation has ended. Please send a new report']);
    $message = field($in, 'message', THREAD_MAX_TEXT);
    if (mb_strlen($message) < 2) reply(422, ['ok' => false, 'error' => 'Message too short']);
    if (!hit("$data/rate/$key-tr", 3600, REPLY_PER_HOUR)) reply(429, ['ok' => false, 'error' => 'Too many messages, try again in an hour']);
    if (!hit("$data/rate/$key-trd", 86400, REPLY_PER_DAY)) reply(429, ['ok' => false, 'error' => 'Too many messages today, try again tomorrow']);
    if (!hit("$data/rate/_thread_global", 86400, REPLY_GLOBAL)) reply(429, ['ok' => false, 'error' => 'Service busy, try again tomorrow']);

    $full = false;
    $now = time();
    $t = thread_update($dir, function (array $t) use ($message, $now, &$full) {
        if (count($t['messages'] ?? []) >= THREAD_MAX_MESSAGES) { $full = true; return null; }
        $t['messages'][] = ['from' => 'user', 'text' => $message, 'at' => $now];
        $t['status'] = 'open';      // a reporter answering reopens a closed thread
        $t['dev_unread'] = true;
        $t['updated'] = $now;
        return $t;
    });
    if ($t === null) reply(503, ['ok' => false, 'error' => 'Could not save your message, try again later']);
    if ($full) reply(409, ['ok' => false, 'error' => 'This conversation is full. Please send a new report']);

    $smtp = smtp_config($data);
    $first = one_line(mb_substr($message, 0, 70));
    $text = "$message\n\n-- Reply on report $id\nAnswer: " . SITE_ADMIN_URL . "?r=$id\n";
    send_plain($smtp, FROM_EMAIL, developer_inbox($smtp, FALLBACK_TO), "[GeoTag Camera] Reply on $id: $first", $text);

    reply(200, ['ok' => true, 'thread' => thread_public($id, $t)]);
}

reply(400, ['ok' => false, 'error' => 'Bad request']);
