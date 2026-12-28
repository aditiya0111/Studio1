import { HOOKLENS_CONFIG } from "./config.js";
import { initializeApp } from "https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut,
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-auth.js";
import {
  collection,
  doc,
  getFirestore,
  limit,
  onSnapshot,
  orderBy,
  query,
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js";

const app = initializeApp(HOOKLENS_CONFIG.firebase);
const auth = getAuth(app);
const db = getFirestore(app, HOOKLENS_CONFIG.firestoreDatabaseId);
const googleProvider = new GoogleAuthProvider();

let currentUser = null;
let unsubProfile = null;
let unsubAnalyses = null;
let toastTimer = null;

function $(id) {
  return document.getElementById(id);
}

function showToast(message) {
  const el = $("toast");
  if (!el) return;
  el.textContent = message;
  el.classList.remove("hidden");
  if (toastTimer) clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.add("hidden"), 2800);
}

function formatDateId(isoOrTimestamp) {
  try {
    const date =
      isoOrTimestamp && typeof isoOrTimestamp.toDate === "function"
        ? isoOrTimestamp.toDate()
        : new Date(isoOrTimestamp);
    if (Number.isNaN(date.getTime())) return "Terbaru";
    return new Intl.DateTimeFormat("id-ID", {
      day: "numeric",
      month: "short",
      year: "numeric",
    }).format(date);
  } catch {
    return "Terbaru";
  }
}

function todayQuotaKey() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, "0");
  const d = String(now.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function applyReleaseMetadata(meta) {
  const versionName = meta.versionName || "1.0";
  const versionCode = meta.versionCode || 1;
  const apkUrl = meta.apkUrl || HOOKLENS_CONFIG.defaultApkUrl;
  const minAndroid = meta.minAndroid || "Android 7.0 (API 24)";
  const apkSize = meta.apkSize || "~20 MB";
  const notes = meta.releaseNotes || "Pembaruan performa dan stabilitas aplikasi.";
  const updatedLabel = formatDateId(meta.updatedAt);

  $("hero-version-text").textContent = `Versi ${versionName} • Build ${versionCode} • Auto-Update`;
  $("hero-build-badge").textContent = `v${versionName}`;
  $("hero-android-meta").textContent = minAndroid;
  $("hero-size-meta").textContent = `Ukuran ${apkSize}`;
  $("hero-update-date").textContent = `Diperbarui otomatis • ${updatedLabel}`;

  $("spec-version").textContent = `v${versionName} (Build ${versionCode})`;
  $("spec-android").textContent = minAndroid;
  $("spec-size").textContent = apkSize;
  $("spec-updated").textContent = updatedLabel;
  $("spec-notes").textContent = notes;

  ["nav-download-btn", "hero-download-btn", "free-download-btn", "info-download-btn"].forEach(
    (id) => {
      const link = $(id);
      if (link) link.href = apkUrl;
    }
  );
}

async function loadLatestVersion() {
  try {
    const res = await fetch(`./version.json?ts=${Date.now()}`, { cache: "no-store" });
    if (res.ok) {
      const data = await res.json();
      applyReleaseMetadata(data);
      return;
    }
  } catch {
    // Fallback to GitHub Releases API below
  }

  try {
    const ghRes = await fetch(
      `https://api.github.com/repos/${HOOKLENS_CONFIG.githubRepo}/releases/latest`
    );
    if (!ghRes.ok) return;
    const rel = await ghRes.json();
    const apkAsset = (rel.assets || []).find((a) => a.name && a.name.endsWith(".apk"));
    applyReleaseMetadata({
      versionName: (rel.tag_name || "1.0").replace(/^v/, ""),
      versionCode: rel.id || 1,
      apkUrl: apkAsset ? apkAsset.browser_download_url : HOOKLENS_CONFIG.defaultApkUrl,
      apkSize: apkAsset ? `~${Math.max(1, Math.round(apkAsset.size / (1024 * 1024)))} MB` : "~20 MB",
      releaseNotes: rel.body || rel.name || "Rilis terbaru dari GitHub.",
      updatedAt: rel.published_at || new Date().toISOString(),
    });
  } catch {
    // Keep default HTML labels if offline
  }
}

function clearFirestoreListeners() {
  if (unsubProfile) {
    unsubProfile();
    unsubProfile = null;
  }
  if (unsubAnalyses) {
    unsubAnalyses();
    unsubAnalyses = null;
  }
}

function setAuthNotice(message, isError = false) {
  const el = $("auth-notice");
  if (!el) return;
  if (!message) {
    el.classList.add("hidden");
    el.textContent = "";
    return;
  }
  el.textContent = message;
  el.classList.toggle("error", isError);
  el.classList.remove("hidden");
}

function setSyncError(message) {
  const el = $("sync-error-notice");
  if (!el) return;
  if (!message) {
    el.classList.add("hidden");
    el.textContent = "";
    return;
  }
  el.textContent = message;
  el.classList.remove("hidden");
}

function renderProfileStats(data) {
  const dailyLimit = Number(data?.dailyLimit ?? 5);
  const lastDate = data?.lastQuotaDate || "";
  const usedToday = lastDate === todayQuotaKey() ? Number(data?.usedToday ?? 0) : 0;
  const remaining = Math.max(0, dailyLimit - usedToday);
  const total = Number(data?.totalAnalyses ?? 0);
  const pct = dailyLimit > 0 ? Math.min(100, Math.round((usedToday / dailyLimit) * 100)) : 0;

  $("stat-remaining").textContent = `${remaining} / ${dailyLimit}`;
  $("stat-used").textContent = String(usedToday);
  $("stat-total").textContent = String(total);
  $("quota-progress").style.width = `${pct}%`;
}

function renderHistoryItems(items) {
  const listEl = $("history-list");
  const emptyEl = $("history-empty");
  const countEl = $("history-count");

  listEl.replaceChildren();
  countEl.textContent = `${items.length} item`;

  if (items.length === 0) {
    emptyEl.classList.remove("hidden");
    return;
  }
  emptyEl.classList.add("hidden");

  for (const item of items) {
    const card = document.createElement("article");
    card.className = "history-item";

    const top = document.createElement("div");
    top.className = "history-top";

    const info = document.createElement("div");
    const title = document.createElement("h4");
    title.textContent = item.productName || "Produk Affiliate";
    const meta = document.createElement("p");
    meta.style.color = "var(--text-muted)";
    meta.style.fontSize = "0.82rem";
    meta.textContent = `${item.category || "Umum"} • CTR ${item.ctrPotential || "-"}`;
    info.append(title, meta);

    const score = document.createElement("div");
    score.className = "history-score";
    score.textContent = String(item.visualScore ?? 0);

    top.append(info, score);
    card.appendChild(top);

    const firstHook = Array.isArray(item.hooks) && item.hooks.length > 0 ? item.hooks[0] : "";
    if (firstHook) {
      const hookEl = document.createElement("p");
      hookEl.className = "history-hook";
      hookEl.textContent = `"${firstHook}"`;
      card.appendChild(hookEl);
    }

    const footer = document.createElement("div");
    footer.className = "history-footer";

    const dateSpan = document.createElement("span");
    dateSpan.style.fontSize = "0.78rem";
    dateSpan.style.color = "var(--text-muted)";
    dateSpan.textContent = item.mp3Filename
      ? `MP3 siap • ${formatDateId(item.createdAt)}`
      : formatDateId(item.createdAt);

    const copyBtn = document.createElement("button");
    copyBtn.type = "button";
    copyBtn.className = "btn btn-outline btn-sm";
    copyBtn.textContent = "Salin Hook & CTA";
    copyBtn.addEventListener("click", async () => {
      const payload = [
        `Produk: ${item.productName || "-"}`,
        firstHook ? `Hook: ${firstHook}` : "",
        item.ctrHeadline ? `CTR: ${item.ctrHeadline}` : "",
        item.ctaButtonText ? `CTA: ${item.ctaButtonText}` : "",
        item.voiceoverScript ? `Voiceover:\n${item.voiceoverScript}` : "",
      ]
        .filter(Boolean)
        .join("\n");
      try {
        await navigator.clipboard.writeText(payload);
        showToast("Hook & CTA berhasil disalin!");
      } catch {
        showToast("Gagal menyalin otomatis.");
      }
    });

    footer.append(dateSpan, copyBtn);
    card.appendChild(footer);
    listEl.appendChild(card);
  }
}

function subscribeUserData(user) {
  clearFirestoreListeners();
  setSyncError("");

  const profileRef = doc(db, "users", user.uid);
  unsubProfile = onSnapshot(
    profileRef,
    (snap) => {
      setSyncError("");
      renderProfileStats(snap.exists() ? snap.data() : null);
    },
    (err) => {
      setSyncError(`Gagal memuat kuota: ${err.message}`);
    }
  );

  const analysesRef = query(
    collection(db, "users", user.uid, "analyses"),
    orderBy("createdAt", "desc"),
    limit(20)
  );
  unsubAnalyses = onSnapshot(
    analysesRef,
    (snap) => {
      setSyncError("");
      const items = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      renderHistoryItems(items);
    },
    (err) => {
      setSyncError(`Gagal memuat riwayat analisa: ${err.message}`);
    }
  );
}

function updateAuthUi(user) {
  currentUser = user;
  const navBtn = $("nav-auth-btn");
  const signedOut = $("sync-signed-out");
  const signedIn = $("sync-signed-in");

  if (!user) {
    clearFirestoreListeners();
    navBtn.textContent = "Masuk Google";
    signedOut.classList.remove("hidden");
    signedIn.classList.add("hidden");
    return;
  }

  navBtn.textContent = user.displayName ? user.displayName.split(" ")[0] : "Akun Saya";
  signedOut.classList.add("hidden");
  signedIn.classList.remove("hidden");
  setAuthNotice("");

  const name = user.displayName || "Kreator Affiliate";
  $("user-name").textContent = name;
  $("user-email").textContent = user.email || "";

  const img = $("user-avatar-img");
  const fallback = $("user-avatar-fallback");
  if (user.photoURL) {
    img.src = user.photoURL;
    img.classList.remove("hidden");
    fallback.classList.add("hidden");
  } else {
    img.classList.add("hidden");
    fallback.classList.remove("hidden");
    fallback.textContent = name.charAt(0).toUpperCase();
  }

  subscribeUserData(user);
}

async function handleGoogleSignIn() {
  setAuthNotice("");
  try {
    await signInWithPopup(auth, googleProvider);
    showToast("Berhasil login & tersinkron!");
    $("sync")?.scrollIntoView({ behavior: "smooth" });
  } catch (err) {
    const code = err?.code || "";
    if (code === "auth/popup-closed-by-user") return;
    if (code === "auth/unauthorized-domain") {
      setAuthNotice(
        `Domain "${window.location.hostname}" belum diizinkan di Firebase Authentication. Tambahkan domain ini di Firebase Console → Authentication → Settings → Authorized domains.`,
        true
      );
      return;
    }
    setAuthNotice(`Gagal login Google: ${err?.message || code}`, true);
  }
}

async function handleSignOut() {
  try {
    await signOut(auth);
    showToast("Anda sudah keluar dari akun Google.");
  } catch {
    showToast("Gagal keluar dari akun.");
  }
}

function buildProOrderText() {
  const email = currentUser?.email || "(belum login — isi email Google Anda)";
  const uid = currentUser?.uid || "(opsional — login dulu agar terisi otomatis)";
  return [
    "Halo Admin HookLens,",
    `Saya ingin memesan/mengaktifkan HookLens Pro (${HOOKLENS_CONFIG.proPriceLabel} ${HOOKLENS_CONFIG.proBillingPeriod}).`,
    `Email Google Akun: ${email}`,
    `User ID: ${uid}`,
    "Mohon informasi langkah pembayaran & aktivasi. Terima kasih!",
  ].join("\n");
}

function openProModal() {
  const text = buildProOrderText();
  $("pro-order-summary").textContent = text;
  const subject = encodeURIComponent("Aktivasi HookLens Pro");
  const body = encodeURIComponent(text);
  $("pro-email-link").href = `mailto:${HOOKLENS_CONFIG.supportEmail}?subject=${subject}&body=${body}`;
  $("pro-modal").classList.remove("hidden");
}

function closeProModal() {
  $("pro-modal").classList.add("hidden");
}

// Wire events
$("nav-auth-btn").addEventListener("click", () => {
  if (currentUser) {
    $("sync")?.scrollIntoView({ behavior: "smooth" });
  } else {
    handleGoogleSignIn();
  }
});
$("hero-google-btn").addEventListener("click", handleGoogleSignIn);
$("sync-login-btn").addEventListener("click", handleGoogleSignIn);
$("signout-btn").addEventListener("click", handleSignOut);

$("buy-pro-btn").addEventListener("click", openProModal);
$("pro-modal-close").addEventListener("click", closeProModal);
$("pro-modal").addEventListener("click", (e) => {
  if (e.target === $("pro-modal")) closeProModal();
});
$("pro-copy-btn").addEventListener("click", async () => {
  try {
    await navigator.clipboard.writeText(buildProOrderText());
    showToast("Format pesanan Pro berhasil disalin!");
  } catch {
    showToast("Gagal menyalin teks.");
  }
});

// Boot
onAuthStateChanged(auth, updateAuthUi);
loadLatestVersion();
