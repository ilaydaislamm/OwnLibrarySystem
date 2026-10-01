const API = "/api";

const state = {
  filter: "all",
  category: "",
  author: "",
  books: [],
  categories: [],
  authors: [],
};

const $ = (id) => document.getElementById(id);

async function api(path, opts = {}) {
  const res = await fetch(API + path, {
    headers: { "Content-Type": "application/json", ...opts.headers },
    ...opts,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.error || `Hata ${res.status}`);
  return data;
}

function toast(msg) {
  const el = $("toast");
  el.textContent = msg;
  el.classList.add("show");
  clearTimeout(toast._t);
  toast._t = setTimeout(() => el.classList.remove("show"), 3000);
}

const titles = { all: "Tüm kitaplar", read: "Okunan kitaplar", unread: "Okunmayan kitaplar" };

function setSelectOptions(selectEl, items, placeholder, selectedValue) {
  selectEl.replaceChildren();
  const empty = document.createElement("option");
  empty.value = "";
  empty.textContent = placeholder;
  selectEl.appendChild(empty);

  if (!items.length) {
    const none = document.createElement("option");
    none.value = "";
    none.textContent = "Kayıt yok";
    none.disabled = true;
    selectEl.appendChild(none);
    return;
  }

  for (const item of items) {
    const opt = document.createElement("option");
    opt.value = item;
    opt.textContent = item;
    selectEl.appendChild(opt);
  }

  if (selectedValue && items.includes(selectedValue)) {
    selectEl.value = selectedValue;
  }
}

function fillFilterSelects() {
  setSelectOptions($("category"), state.categories, "Tüm kategoriler", state.category);
  setSelectOptions($("author"), state.authors, "Tüm yazarlar", state.author);
}

async function loadLookups() {
  const [cats, auths] = await Promise.all([
    api("/categories"),
    api("/authors"),
  ]);
  state.categories = cats.categories || [];
  state.authors = auths.authors || [];
  fillFilterSelects();
}

function buildTitle() {
  let title = titles[state.filter];
  if (state.author) title = `Yazar: ${state.author}`;
  else if (state.category) title = `Kategori: ${state.category}`;
  if (state.author || state.category) {
    if (state.filter === "read") title += " · Okunan";
    else if (state.filter === "unread") title += " · Okunmayan";
  }
  return title;
}

async function load() {
  $("grid").closest(".main").classList.add("is-loading");
  try {
    await api("/health");
    $("status").textContent = "MySQL bağlı";
    $("status").className = "status ok";

    await loadLookups();

    const params = new URLSearchParams({ filter: state.filter });
    if (state.author) params.set("author", state.author);
    else if (state.category) params.set("category", state.category);

    const [booksRes, statsRes] = await Promise.all([
      api("/books?" + params),
      api("/stats"),
    ]);

    state.books = booksRes.books || [];
    $("stat-total").textContent = statsRes.total ?? 0;
    $("stat-read").textContent = statsRes.read ?? 0;
    $("stat-unread").textContent = statsRes.unread ?? 0;

    render();
  } catch (e) {
    $("status").textContent = "Bağlantı yok";
    $("status").className = "status err";
    toast(e.message + " — http://localhost:8080 üzerinden açın");
  } finally {
    $("grid").closest(".main").classList.remove("is-loading");
  }
}

function esc(s) {
  const d = document.createElement("div");
  d.textContent = s;
  return d.innerHTML;
}

function render() {
  $("title").textContent = buildTitle();
  $("count").textContent = state.books.length + " kitap";

  if (!state.books.length) {
    $("grid").innerHTML = "";
    $("empty").classList.remove("hidden");
    return;
  }
  $("empty").classList.add("hidden");

  $("grid").innerHTML = state.books.map((b, i) => `
    <article class="card">
      <h3>${esc(b.name)}</h3>
      <p class="meta">${esc(b.author)}</p>
      <span class="cat">${esc(b.category)}</span>
      <span class="badge ${b.situation ? "read" : "unread"}">${b.situation ? "Okundu" : "Okunmadı"}</span>
      <button type="button" data-i="${i}" ${b.situation ? "disabled" : ""}>Okundu işaretle</button>
    </article>
  `).join("");

  $("grid").querySelectorAll("button[data-i]").forEach((btn) => {
    btn.onclick = async () => {
      const book = state.books[+btn.dataset.i];
      if (!book || book.situation) return;
      btn.disabled = true;
      try {
        await api("/books/mark-read", {
          method: "POST",
          body: JSON.stringify({ name: book.name }),
        });
        toast(`"${book.name}" güncellendi.`);
        await load();
      } catch (e) {
        toast(e.message);
        btn.disabled = false;
      }
    };
  });
}

document.querySelectorAll(".filter").forEach((btn) => {
  btn.onclick = () => {
    document.querySelectorAll(".filter").forEach((b) => b.classList.remove("active"));
    btn.classList.add("active");
    state.filter = btn.dataset.filter;
    load();
  };
});

$("category").onchange = () => {
  state.category = $("category").value;
  if (state.category) {
    state.author = "";
    $("author").value = "";
  }
  load();
};

$("author").onchange = () => {
  state.author = $("author").value;
  if (state.author) {
    state.category = "";
    $("category").value = "";
  }
  load();
};

$("form-add").onsubmit = async (e) => {
  e.preventDefault();
  const name = $("in-name").value.trim();
  const author = $("in-author").value.trim();
  const category = $("in-category").value.trim();
  if (!name || !author || !category) {
    toast("Kitap adı, yazar ve kategori zorunludur.");
    return;
  }
  try {
    await api("/books", {
      method: "POST",
      body: JSON.stringify({ name, author, category, situation: $("in-read").checked }),
    });
    toast("Kitap eklendi.");
    e.target.reset();
    await load();
  } catch (err) {
    toast(err.message);
  }
};

load();
