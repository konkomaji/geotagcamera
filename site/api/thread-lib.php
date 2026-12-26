<?php
/**
 * Shared helpers for report.php, thread.php and admin.php: request-field
 * cleaning, rate limiting, the data folder outside the web root, and report
 * threads (the two-way conversation between a reporter and the developer).
 * Defines functions only; requesting this file directly returns 404.
 *
 * A thread lives next to its report: geotag-report-data/reports/<id>/thread.json
 *   { "token_hash": sha256 of the secret the app got back when it sent the report,
 *     "status": "open" | "closed",
 *     "dev_unread": true when the reporter wrote last and the developer hasn't looked,
 *     "updated": unix time of the last message,
 *     "messages": [ { "from": "user" | "dev", "text": "...", "at": unix time } ] }
 * Only the app that sent the report holds the token, so only it can read the
 * thread or answer in it. The token is never stored in plain text.
 */
declare(strict_types=1);
if (realpath($_SERVER['SCRIPT_FILENAME'] ?? '') === __FILE__) { http_response_code(404); exit; }

const THREAD_KEEP_DAYS    = 90;     // a report with a conversation is kept this long after its last message
const THREAD_MAX_MESSAGES = 60;
const THREAD_MAX_TEXT     = 4000;
const SITE_ADMIN_URL      = 'https://konkomaji.com/geotagcamera/api/admin.php';

function field(array $in, string $key, int $max): string {
    $v = $in[$key] ?? '';
    if (!is_string($v)) return '';
    // Strip control characters except tab and newline; cap length.
    $v = preg_replace('/[^\P{C}\t\n]/u', '', $v) ?? '';
    return mb_substr(trim($v), 0, $max);
}

function one_line(string $s): string {
    return trim(preg_replace('/[\r\n]+/', ' ', $s) ?? '');
}

/** Sliding-window counter in a file. True while under $limit hits in the last $window seconds. */
function hit(string $file, int $window, int $limit): bool {
    $now = time();
    $fh = @fopen($file, 'c+');
    if (!$fh) return true; // never block because the limiter can't write
    flock($fh, LOCK_EX);
    $times = array_filter(array_map('intval', explode(',', (string)stream_get_contents($fh))), fn($t) => $t > $now - $window);
    $ok = count($times) < $limit;
    if ($ok) $times[] = $now;
    ftruncate($fh, 0); rewind($fh); fwrite($fh, implode(',', $times));
    flock($fh, LOCK_UN); fclose($fh);
    return $ok;
}

/** geotag-report-data, next to public_html (never served), with its sub-folders. */
function report_data_dir(): string {
    $data = dirname(__DIR__, 3) . '/geotag-report-data';
    if (!is_dir($data) && !@mkdir($data, 0700, true)) {
        $data = sys_get_temp_dir() . '/geotag-report-data';
        @mkdir($data, 0700, true);
    }
    foreach (['rate', 'seen', 'reports', 'spam'] as $d) @mkdir("$data/$d", 0700);
    return $data;
}

function data_salt(string $data): string {
    $saltFile = "$data/salt";
    if (!is_file($saltFile)) @file_put_contents($saltFile, bin2hex(random_bytes(16)));
    return (string)@file_get_contents($saltFile);
}

/** The caller's address as a short salted hash; a whole IPv6 /64 counts as one address. */
function client_key(string $salt): string {
    $ip = $_SERVER['REMOTE_ADDR'] ?? '';
    if (filter_var($ip, FILTER_VALIDATE_IP, FILTER_FLAG_IPV6)) {
        $ip = bin2hex(str_starts_with($b = inet_pton($ip), str_repeat("\0", 10) . "\xff\xff") ? $b : substr($b, 0, 8));
    }
    return substr(hash('sha256', $salt . $ip), 0, 24);
}

function smtp_config(string $data): ?array {
    $smtp = @parse_ini_file("$data/smtp.ini");
    return is_array($smtp) ? $smtp : null;
}

function developer_inbox(?array $smtp, string $fallback): string {
    return ($smtp && !empty($smtp['to']) && filter_var($smtp['to'], FILTER_VALIDATE_EMAIL)) ? $smtp['to'] : $fallback;
}

/** Report ids look like 20261201-124924-67476a. Anything else is refused before touching the disk. */
function valid_report_id(string $id): bool {
    return (bool)preg_match('/^\d{8}-\d{6}-[0-9a-f]{6}$/', $id);
}

/** Path of a genuine (not quarantined) report, or null. */
function report_path(string $data, string $id): ?string {
    if (!valid_report_id($id)) return null;
    $dir = "$data/reports/$id";
    return is_dir($dir) ? $dir : null;
}

function thread_read(string $dir): array {
    $t = json_decode((string)@file_get_contents("$dir/thread.json"), true);
    return is_array($t) ? $t : ['token_hash' => '', 'status' => 'open', 'dev_unread' => false, 'updated' => 0, 'messages' => []];
}

/** Read-modify-write under an exclusive lock. $fn gets the thread and returns the new one, or null to leave it. */
function thread_update(string $dir, callable $fn): ?array {
    $fh = @fopen("$dir/thread.json", 'c+');
    if (!$fh) return null;
    flock($fh, LOCK_EX);
    $t = json_decode((string)stream_get_contents($fh), true);
    if (!is_array($t)) $t = ['token_hash' => '', 'status' => 'open', 'dev_unread' => false, 'updated' => 0, 'messages' => []];
    $new = $fn($t);
    if (is_array($new)) {
        ftruncate($fh, 0); rewind($fh);
        fwrite($fh, json_encode($new, JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE));
        fflush($fh);
    }
    flock($fh, LOCK_UN); fclose($fh);
    @touch($dir); // the hourly sweep ages a report by its folder's time
    return is_array($new) ? $new : $t;
}

function thread_token_ok(array $t, string $token): bool {
    $h = (string)($t['token_hash'] ?? '');
    return $h !== '' && preg_match('/^[0-9a-f]{64}$/', $token) === 1 && hash_equals($h, hash('sha256', $token));
}

/** What the app is allowed to see: the messages and the status, nothing about the report's internals. */
function thread_public(string $id, array $t): array {
    return [
        'id' => $id,
        'status' => ($t['status'] ?? 'open') === 'closed' ? 'closed' : 'open',
        'messages' => array_values(array_map(fn($m) => [
            'from' => ($m['from'] ?? '') === 'dev' ? 'dev' : 'user',
            'text' => (string)($m['text'] ?? ''),
            'at'   => (int)($m['at'] ?? 0),
        ], $t['messages'] ?? [])),
    ];
}

/** Days a report folder is kept: longer once the developer has answered in it. */
function report_keep_days(string $dir, int $default): int {
    if (!is_file("$dir/thread.json")) return $default;
    foreach (thread_read($dir)['messages'] ?? [] as $m) if (($m['from'] ?? '') === 'dev') return THREAD_KEEP_DAYS;
    return $default;
}
