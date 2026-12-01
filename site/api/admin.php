<?php
/**
 * GeoTag Camera report inbox for the developer: read reports, answer them,
 * close or reopen conversations. Answers reach the reporter inside the app
 * (it checks thread.php in the background and shows a notification) and,
 * when the reporter left an email address, by email too.
 *
 * Login: one password. Its bcrypt hash lives in geotag-report-data/smtp.ini
 * (outside public_html, never in the repository):
 *   admin_hash = "$2y$12$..."
 * With no hash set, this page shows a form that turns a password into that
 * line; it stores nothing itself.
 *
 * Hardening: session cookie Secure + HttpOnly + SameSite=Strict scoped to this
 * folder, new session id on login, 12 h idle limit, CSRF token on every POST,
 * 5 login attempts per 15 min per address (30 per hour overall), strict CSP,
 * no framing, no referrer, noindex. Screenshots are streamed only after login
 * and only by fixed file names.
 */
declare(strict_types=1);

ini_set('display_errors', '0');
error_reporting(E_ALL);

const FROM_EMAIL   = 'hello@konkomaji.com';
const IDLE_SECONDS = 12 * 3600;
const LIST_LIMIT   = 200;

require __DIR__ . '/mailer.php';
require __DIR__ . '/thread-lib.php';

header('X-Content-Type-Options: nosniff');
header('X-Frame-Options: DENY');
header('Referrer-Policy: no-referrer');
header('Cache-Control: no-store');
header('X-Robots-Tag: noindex, nofollow');
header("Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; img-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'");

$data = report_data_dir();
$smtp = smtp_config($data);
$adminHash = is_array($smtp) ? (string)($smtp['admin_hash'] ?? '') : '';
$self = strtok($_SERVER['REQUEST_URI'] ?? 'admin.php', '?') ?: 'admin.php';

function h(string $s): string { return htmlspecialchars($s, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8'); }

function page(string $title, string $body): void {
    header('Content-Type: text/html; charset=utf-8');
    echo '<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">'
        . '<meta name="robots" content="noindex,nofollow"><title>' . h($title) . '</title><style>'
        . ':root{color-scheme:light dark;--fg:#16181d;--mute:#5d6470;--bg:#f6f7f9;--card:#fff;--line:#dfe2e7;--acc:#0b5cd5;--warn:#a13d00;--dev:#e8f0fe;--user:#fff}'
        . '@media (prefers-color-scheme:dark){:root{--fg:#e8eaee;--mute:#9aa1ad;--bg:#111317;--card:#1a1d23;--line:#2c313a;--acc:#7aa7ff;--warn:#ffb27a;--dev:#1c2a44;--user:#1a1d23}}'
        . 'body{margin:0;font:15px/1.5 system-ui,sans-serif;background:var(--bg);color:var(--fg)}main{max-width:860px;margin:0 auto;padding:16px}'
        . 'a{color:var(--acc)}h1{font-size:20px;margin:8px 0 16px}h2{font-size:16px;margin:20px 0 8px}'
        . '.card{background:var(--card);border:1px solid var(--line);border-radius:10px;padding:12px 14px;margin:8px 0}'
        . '.row{display:flex;gap:8px;align-items:baseline;flex-wrap:wrap}.mute{color:var(--mute);font-size:13px}.tag{font-size:12px;border:1px solid var(--line);border-radius:99px;padding:0 8px}'
        . '.new{border-color:var(--acc);color:var(--acc)}.warn{color:var(--warn)}pre{white-space:pre-wrap;word-break:break-word;font:13px/1.45 ui-monospace,monospace;margin:0}'
        . '.msg{border-radius:10px;padding:10px 12px;margin:8px 0;border:1px solid var(--line)}.msg.dev{background:var(--dev);margin-left:40px}.msg.user{background:var(--user);margin-right:40px}'
        . 'textarea,input[type=password]{width:100%;box-sizing:border-box;font:inherit;padding:10px;border:1px solid var(--line);border-radius:8px;background:var(--card);color:var(--fg)}textarea{min-height:140px}'
        . 'button{font:inherit;padding:8px 16px;border-radius:8px;border:1px solid var(--line);background:var(--card);color:var(--fg);cursor:pointer}button.primary{background:var(--acc);border-color:var(--acc);color:#fff}'
        . 'details{margin:6px 0}summary{cursor:pointer;color:var(--mute)}img.shot{max-width:100%;border-radius:8px;border:1px solid var(--line);margin:6px 0}'
        . '.top{display:flex;justify-content:space-between;align-items:center}</style></head><body><main>' . $body . '</main></body></html>';
    exit;
}

// ---- setup: no password configured yet ------------------------------------------------
if (!preg_match('/^\$2[aby]\$\d\d\$.{53}$/', $adminHash)) {
    $out = '';
    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'POST') {
        $pw = (string)($_POST['pw'] ?? '');
        $out = strlen($pw) < 12
            ? '<p class="warn">Use at least 12 characters.</p>'
            : '<p>Add this line to <code>geotag-report-data/smtp.ini</code>, then reload this page:</p><div class="card"><pre>admin_hash = "'
              . h(password_hash($pw, PASSWORD_BCRYPT, ['cost' => 12])) . '"</pre></div>';
    }
    page('Set up report inbox', '<h1>Set up the report inbox</h1><p class="mute">No admin password is configured. This page only turns a password into a hash; it stores nothing.</p>'
        . $out . '<form method="post" class="card"><label>New password<br><input type="password" name="pw" autocomplete="new-password" minlength="12" required></label><p><button class="primary">Make hash</button></p></form>');
}

// ---- session ----------------------------------------------------------------------------
session_name('gtadmin');
session_set_cookie_params(['lifetime' => 0, 'path' => dirname($self) . '/', 'secure' => true, 'httponly' => true, 'samesite' => 'Strict']);
session_start();
if (!empty($_SESSION['auth']) && time() - (int)($_SESSION['seen'] ?? 0) > IDLE_SECONDS) { $_SESSION = []; session_regenerate_id(true); }
if (empty($_SESSION['csrf'])) $_SESSION['csrf'] = bin2hex(random_bytes(16));
$csrf = $_SESSION['csrf'];
$post = ($_SERVER['REQUEST_METHOD'] ?? '') === 'POST';
if ($post && !hash_equals($csrf, (string)($_POST['csrf'] ?? ''))) { http_response_code(400); page('Expired', '<p>The form expired. <a href="' . h($self) . '">Reload</a> and try again.</p>'); }
$csrfField = '<input type="hidden" name="csrf" value="' . h($csrf) . '">';

if (empty($_SESSION['auth'])) {
    $err = '';
    if ($post && isset($_POST['pw'])) {
        $key = client_key(data_salt($data));
        if (!hit("$data/rate/admin-$key", 900, 5) || !hit("$data/rate/_admin_global", 3600, 30)) {
            http_response_code(429);
            $err = '<p class="warn">Too many attempts. Wait 15 minutes.</p>';
        } elseif (password_verify((string)$_POST['pw'], $adminHash)) {
            session_regenerate_id(true);
            $_SESSION['auth'] = true; $_SESSION['seen'] = time();
            $_SESSION['csrf'] = bin2hex(random_bytes(16));
            $r = (string)($_POST['r'] ?? '');
            header('Location: ' . $self . (valid_report_id($r) ? '?r=' . $r : ''), true, 303);
            exit;
        } else {
            usleep(400000);
            $err = '<p class="warn">Wrong password.</p>';
        }
    }
    $r = (string)($_GET['r'] ?? $_POST['r'] ?? '');
    page('Report inbox', '<h1>GeoTag Camera reports</h1>' . $err . '<form method="post" class="card">' . $csrfField
        . (valid_report_id($r) ? '<input type="hidden" name="r" value="' . h($r) . '">' : '')
        . '<label>Password<br><input type="password" name="pw" autocomplete="current-password" required autofocus></label><p><button class="primary">Sign in</button></p></form>');
}
$_SESSION['seen'] = time();

// ---- actions ----------------------------------------------------------------------------
if ($post) {
    $act = (string)($_POST['act'] ?? '');
    if ($act === 'logout') { $_SESSION = []; session_destroy(); header('Location: ' . $self, true, 303); exit; }
    $id = (string)($_POST['r'] ?? '');
    $dir = report_path($data, $id);
    if ($dir === null) { http_response_code(404); page('Not found', '<p>That report no longer exists. <a href="' . h($self) . '">Back</a></p>'); }
    $note = '';
    if ($act === 'reply') {
        $text = field($_POST, 'text', THREAD_MAX_TEXT);
        if (mb_strlen($text) >= 2) {
            $now = time();
            thread_update($dir, function (array $t) use ($text, $now) {
                $t['messages'][] = ['from' => 'dev', 'text' => $text, 'at' => $now];
                $t['status'] = 'open'; $t['dev_unread'] = false; $t['updated'] = $now;
                return $t;
            });
            $note = 'sent';
            $report = json_decode((string)@file_get_contents("$dir/report.json"), true) ?: [];
            $contact = (string)($report['contact'] ?? '');
            if (!empty($_POST['email']) && filter_var($contact, FILTER_VALIDATE_EMAIL)) {
                $mail = "$text\n\n--\nGeoTag Camera developer, about your report $id.\n"
                    . "You can also answer in the app: Settings > My reports.\n";
                $note = send_plain($smtp, FROM_EMAIL, $contact, 'Re: your GeoTag Camera report', $mail, FROM_EMAIL) ? 'sent+mail' : 'sent+mailfail';
            }
        }
    } elseif ($act === 'close' || $act === 'reopen') {
        thread_update($dir, function (array $t) use ($act) { $t['status'] = $act === 'close' ? 'closed' : 'open'; $t['dev_unread'] = false; return $t; });
    }
    header('Location: ' . $self . '?r=' . $id . ($note ? '&n=' . $note : ''), true, 303);
    exit;
}

// ---- screenshot -------------------------------------------------------------------------
if (isset($_GET['img'])) {
    $dir = report_path($data, (string)($_GET['r'] ?? ''));
    $name = (string)$_GET['img'];
    if ($dir === null || !preg_match('/^screenshot-[1-3]\.(jpg|png|webp)$/', $name) || !is_file("$dir/$name")) { http_response_code(404); exit; }
    header('Content-Type: ' . ['jpg' => 'image/jpeg', 'png' => 'image/png', 'webp' => 'image/webp'][pathinfo($name, PATHINFO_EXTENSION)]);
    readfile("$dir/$name");
    exit;
}

$logout = '<form method="post">' . $csrfField . '<input type="hidden" name="act" value="logout"><button>Sign out</button></form>';

// ---- one report -------------------------------------------------------------------------
if (isset($_GET['r'])) {
    $id = (string)$_GET['r'];
    $dir = report_path($data, $id);
    if ($dir === null) { http_response_code(404); page('Not found', '<p>That report no longer exists (reports without an answer are kept 30 days). <a href="' . h($self) . '">Back</a></p>'); }
    $rep = json_decode((string)@file_get_contents("$dir/report.json"), true) ?: [];
    $hasThread = is_file("$dir/thread.json");
    $t = thread_read($dir);
    if ($hasThread && !empty($t['dev_unread'])) thread_update($dir, function (array $x) { $x['dev_unread'] = false; return $x; });

    $notes = ['sent' => 'Reply saved. The app will pick it up.', 'sent+mail' => 'Reply saved and emailed.', 'sent+mailfail' => 'Reply saved. The email could not be sent.'];
    $b = '<div class="top"><a href="' . h($self) . '">&larr; All reports</a>' . $logout . '</div>';
    $b .= '<h1>' . h(ucfirst((string)($rep['kind'] ?? 'report'))) . ' &middot; ' . h($id) . '</h1>';
    if (isset($notes[$_GET['n'] ?? ''])) $b .= '<p class="card">' . h($notes[$_GET['n']]) . '</p>';
    $b .= '<div class="card"><div class="row"><span class="mute">App</span> ' . h((string)($rep['app'] ?? '')) . '</div>';
    if (!empty($rep['contact'])) $b .= '<div class="row"><span class="mute">Email</span> ' . h((string)$rep['contact']) . '</div>';
    if (!empty($rep['device'])) $b .= '<details><summary>Device</summary><pre>' . h((string)$rep['device']) . '</pre></details>';
    if (!empty($rep['crash'])) $b .= '<details><summary>Crash details</summary><pre>' . h((string)$rep['crash']) . '</pre></details>';
    if (!empty($rep['log'])) $b .= '<details><summary>App log</summary><pre>' . h((string)$rep['log']) . '</pre></details>';
    foreach ($rep['images'] ?? [] as $img) {
        if (is_string($img) && preg_match('/^screenshot-[1-3]\.(jpg|png|webp)$/', $img)) {
            $b .= '<img class="shot" alt="Screenshot" src="' . h($self . '?r=' . $id . '&img=' . $img) . '">';
        }
    }
    foreach ($rep['videos'] ?? [] as $v) $b .= '<p class="mute">Screen recording on the server: geotag-report-data/reports/' . h($id) . '/' . h((string)$v) . '</p>';
    $b .= '</div>';

    $b .= '<h2>Conversation' . (($t['status'] ?? 'open') === 'closed' ? ' <span class="tag">closed</span>' : '') . '</h2>';
    $msgs = $t['messages'] ?? [];
    if (!$msgs) $msgs = [['from' => 'user', 'text' => (string)($rep['message'] ?? ''), 'at' => filemtime($dir)]];
    foreach ($msgs as $m) {
        $dev = ($m['from'] ?? '') === 'dev';
        $b .= '<div class="msg ' . ($dev ? 'dev' : 'user') . '"><div class="mute">' . ($dev ? 'You' : 'Reporter') . ' &middot; ' . h(date('j M Y, H:i', (int)($m['at'] ?? 0))) . '</div><pre>' . h((string)($m['text'] ?? '')) . '</pre></div>';
    }

    $canApp = $hasThread && !empty($t['token_hash']);
    $canMail = filter_var((string)($rep['contact'] ?? ''), FILTER_VALIDATE_EMAIL) !== false;
    if (!$canApp) {
        $b .= '<p class="card warn">This report came from an app version without in-app replies (before 1.4.4). '
            . ($canMail ? 'Your answer can still go out by email.' : 'The reporter left no email, so they cannot receive an answer. It is kept here for your notes.') . '</p>';
    }
    $b .= '<form method="post" class="card">' . $csrfField . '<input type="hidden" name="r" value="' . h($id) . '"><input type="hidden" name="act" value="reply">'
        . '<textarea name="text" maxlength="' . THREAD_MAX_TEXT . '" placeholder="Write your answer" required></textarea>'
        . ($canMail ? '<p><label><input type="checkbox" name="email" value="1"' . ($canApp ? '' : ' checked') . '> Also email it to ' . h((string)$rep['contact']) . '</label></p>' : '')
        . '<p><button class="primary">Send answer</button></p></form>';
    $closed = ($t['status'] ?? 'open') === 'closed';
    $b .= '<form method="post">' . $csrfField . '<input type="hidden" name="r" value="' . h($id) . '"><input type="hidden" name="act" value="' . ($closed ? 'reopen' : 'close') . '">'
        . '<button>' . ($closed ? 'Reopen conversation' : 'Close conversation') . '</button> <span class="mute">Closed conversations stop the app checking for answers; a new message from the reporter reopens it.</span></form>';
    page("Report $id", $b);
}

// ---- list -------------------------------------------------------------------------------
$dirs = glob("$data/reports/*", GLOB_ONLYDIR) ?: [];
rsort($dirs);
$rows = []; $waiting = 0;
foreach (array_slice($dirs, 0, LIST_LIMIT) as $dir) {
    $id = basename($dir);
    if (!valid_report_id($id)) continue;
    $rep = json_decode((string)@file_get_contents("$dir/report.json"), true) ?: [];
    $t = is_file("$dir/thread.json") ? thread_read($dir) : null;
    $msgs = $t['messages'] ?? [];
    $last = $msgs ? end($msgs) : null;
    $needs = $t ? (!empty($t['dev_unread']) && ($t['status'] ?? 'open') !== 'closed') : true;
    if ($needs) $waiting++;
    $first = one_line(mb_substr(strtok((string)($rep['message'] ?? ''), "\n") ?: '', 0, 110));
    $model = preg_match('/^Device: (.+)$/m', (string)($rep['device'] ?? ''), $mm) ? $mm[1] : '';
    $rows[] = '<a class="card" style="display:block;text-decoration:none;color:inherit" href="' . h($self . '?r=' . $id) . '">'
        . '<div class="row">' . ($needs ? '<span class="tag new">needs answer</span>' : '')
        . (($t['status'] ?? '') === 'closed' ? '<span class="tag">closed</span>' : '')
        . (!empty($rep['crash']) ? '<span class="tag warn">crash</span>' : '')
        . '<strong>' . h(ucfirst((string)($rep['kind'] ?? 'report'))) . '</strong><span>' . h($first) . '</span></div>'
        . '<div class="mute">' . h($id) . ' &middot; ' . h((string)($rep['app'] ?? '')) . ($model ? ' &middot; ' . h($model) : '')
        . ($msgs ? ' &middot; ' . count($msgs) . ' message' . (count($msgs) > 1 ? 's' : '') : '')
        . ($last && ($last['from'] ?? '') === 'dev' ? ' &middot; you answered last' : '') . '</div></a>';
}
page('Report inbox', '<div class="top"><h1>GeoTag Camera reports</h1>' . $logout . '</div>'
    . '<p class="mute">' . count($rows) . ' reports kept, ' . $waiting . ' waiting for an answer. Quarantined spam is not listed.</p>'
    . ($rows ? implode('', $rows) : '<p class="card">No reports.</p>'));
