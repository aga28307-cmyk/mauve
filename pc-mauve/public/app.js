(() => {
  const STORAGE_KEY = "mauve_desktop_state_v1";
  const AUTH_STORAGE_KEY = "mauve_desktop_auth_v1";
  const OWNER_DATA_PREFIX = "mauve_desktop_owner_v1_";

  const CURATED = [
    { kpId: "258687", title: "Интерстеллар", originalTitle: "Interstellar", year: 2014, ratingKp: 8.6, mediaType: "FILM", genres: ["Фантастика", "Драма", "Приключения"], duration: "2 ч 49 мин", synopsis: "Когда засуха и пыльные бури приводят человечество к кризису, исследователи отправляются сквозь червоточину в поисках новой планеты.", posterUrl: "https://st.kp.yandex.net/images/film_big/258687.jpg", isFeatured: true, isTop250: true },
    { kpId: "4540126", title: "Дюна: Часть вторая", originalTitle: "Dune: Part Two", year: 2024, ratingKp: 8.2, mediaType: "FILM", genres: ["Фантастика", "Приключения", "Драма"], duration: "2 ч 46 мин", synopsis: "Пол Атрейдес объединяется с фрименами на пустынной планете Арракис, чтобы отомстить за гибель своей семьи.", posterUrl: "https://st.kp.yandex.net/images/film_big/4540126.jpg", isFeatured: true, isNewRelease: true },
    { kpId: "4664634", title: "Оппенгеймер", originalTitle: "Oppenheimer", year: 2023, ratingKp: 8.1, mediaType: "FILM", genres: ["Драма", "Биография", "История"], duration: "3 ч", synopsis: "История физика Роберта Оппенгеймера, возглавившего разработку первого ядерного оружия.", posterUrl: "https://st.kp.yandex.net/images/film_big/4664634.jpg", isFeatured: true, isNewRelease: true },
    { kpId: "447301", title: "Начало", originalTitle: "Inception", year: 2010, ratingKp: 8.7, mediaType: "FILM", genres: ["Фантастика", "Триллер", "Боевик"], duration: "2 ч 28 мин", synopsis: "Кобб извлекает секреты из подсознания во время сна, но получает обратную задачу — внедрить идею.", posterUrl: "https://st.kp.yandex.net/images/film_big/447301.jpg", isFeatured: true, isTop250: true },
    { kpId: "361", title: "Бойцовский клуб", originalTitle: "Fight Club", year: 1999, ratingKp: 8.7, mediaType: "FILM", genres: ["Триллер", "Драма", "Криминал"], duration: "2 ч 19 мин", synopsis: "Страдающий от бессонницы офисный работник встречает загадочного Тайлера Дёрдена и создаёт подпольный клуб.", posterUrl: "https://st.kp.yandex.net/images/film_big/361.jpg", isTop250: true },
    { kpId: "404900", title: "Во все тяжкие", originalTitle: "Breaking Bad", year: 2008, ratingKp: 8.9, mediaType: "SERIES", genres: ["Криминал", "Драма", "Триллер"], duration: "5 сезонов", synopsis: "Учитель химии Уолтер Уайт узнаёт о тяжёлом диагнозе и решается на опасный путь ради обеспечения семьи.", posterUrl: "https://st.kp.yandex.net/images/film_big/404900.jpg", isTop250: true },
    { kpId: "535341", title: "1+1", originalTitle: "Intouchables", year: 2011, ratingKp: 8.8, mediaType: "FILM", genres: ["Драма", "Комедия"], duration: "1 ч 52 мин", synopsis: "Неожиданная дружба богатого аристократа и парня из пригорода меняет жизни обоих.", posterUrl: "https://st.kp.yandex.net/images/film_big/535341.jpg", isTop250: true },
    { kpId: "397667", title: "Остров проклятых", originalTitle: "Shutter Island", year: 2009, ratingKp: 8.5, mediaType: "FILM", genres: ["Триллер", "Детектив", "Драма"], duration: "2 ч 18 мин", synopsis: "Два судебных пристава прибывают на отдалённый остров, чтобы расследовать исчезновение пациентки клиники.", posterUrl: "https://st.kp.yandex.net/images/film_big/397667.jpg", isTop250: true },
    { kpId: "1143242", title: "Джентльмены", originalTitle: "The Gentlemen", year: 2019, ratingKp: 8.6, mediaType: "FILM", genres: ["Криминал", "Комедия", "Боевик"], duration: "1 ч 53 мин", synopsis: "Талантливый делец в Лондоне решает продать свою империю, запуская цепь остроумных интриг.", posterUrl: "https://st.kp.yandex.net/images/film_big/1143242.jpg", isTop250: true },
    { kpId: "589290", title: "Бегущий по лезвию 2049", originalTitle: "Blade Runner 2049", year: 2017, ratingKp: 7.8, mediaType: "FILM", genres: ["Фантастика", "Триллер", "Драма"], duration: "2 ч 44 мин", synopsis: "Офицер Кей раскрывает тайну, способную погрузить остатки общества в хаос.", posterUrl: "https://st.kp.yandex.net/images/film_big/589290.jpg" },
    { kpId: "370", title: "Унесённые призраками", originalTitle: "Sen to Chihiro", year: 2001, ratingKp: 8.5, mediaType: "FILM", genres: ["Аниме", "Фэнтези", "Приключения"], duration: "2 ч 5 мин", synopsis: "Десятилетняя Тихиро попадает в загадочный мир духов и должна спасти своих родителей.", posterUrl: "https://st.kp.yandex.net/images/film_big/370.jpg", isTop250: true },
    { kpId: "4445150", title: "Аркейн", originalTitle: "Arcane: League of Legends", year: 2021, ratingKp: 8.7, mediaType: "SERIES", genres: ["Аниме", "Фантастика", "Драма"], duration: "2 сезона", synopsis: "История двух сестёр по разные стороны противостояния технологичного Пилтовера и мрачного Зауна.", posterUrl: "https://st.kp.yandex.net/images/film_big/4445150.jpg", isNewRelease: true }
  ];

  const THEMES = [
    // Classic themes (preserved untouched)
    { id: "mauve", title: "Mauve", subtitle: "Пыльная роза", isLight: false, canvas: "#0B070A", surface: "#1E161B", dot: "#C9A6B6", isNew: false },
    { id: "obsidian", title: "Обсидиан", subtitle: "Тёмный графит", isLight: false, canvas: "#0A0A0D", surface: "#18181E", dot: "#D6D3D8", isNew: false },
    { id: "slate", title: "Ночной шифер", subtitle: "Глубокий синий", isLight: false, canvas: "#0E141C", surface: "#17202A", dot: "#9BB6D4", isNew: false },
    { id: "amoled", title: "AMOLED", subtitle: "Чистый чёрный", isLight: false, canvas: "#000000", surface: "#141013", dot: "#C9A6B6", isNew: false },
    { id: "light", title: "Светлая", subtitle: "Светлый iOS", isLight: true, canvas: "#F4F1F3", surface: "#FFFFFF", dot: "#845B6E", isNew: false },
    // New curated editions
    { id: "forest", title: "Хвойная ночь", subtitle: "Глубокий изумруд", isLight: false, canvas: "#070E0B", surface: "#13221C", dot: "#8CD1BC", isNew: true },
    { id: "velvet", title: "Бархатная слива", subtitle: "Вино и графит", isLight: false, canvas: "#11070C", surface: "#23121B", dot: "#E07A8E", isNew: true },
    { id: "espresso", title: "Эспрессо", subtitle: "Тёплый шоколад", isLight: false, canvas: "#0E0A08", surface: "#1F1713", dot: "#E5C185", isNew: true },
    { id: "frost", title: "Северный лёд", subtitle: "Полярный сапфир", isLight: false, canvas: "#091017", surface: "#14212E", dot: "#8EC8F6", isNew: true },
    { id: "paper", title: "Тёплая бумага", subtitle: "Кремовый светлый", isLight: true, canvas: "#F5EFE6", surface: "#FFFCF7", dot: "#9A722B", isNew: true },
    { id: "rosequartz", title: "Розовый кварц", subtitle: "Нежный светлый", isLight: true, canvas: "#F8EFF3", surface: "#FFFFFF", dot: "#B6554F", isNew: true }
  ];

  const ACCENTS = [
    // Classic accents (preserved untouched)
    { id: "mauve", title: "Mauve", dark: "#C9A6B6", light: "#845B6E", onDark: "#140E12", isNew: false },
    { id: "silver", title: "Графит", dark: "#D6D3D8", light: "#28252C", onDark: "#121114", isNew: false },
    { id: "slate", title: "Индиго", dark: "#9BB6D4", light: "#3E658C", onDark: "#0F161E", isNew: false },
    { id: "sage", title: "Шалфей", dark: "#A7C1B2", light: "#476F5B", onDark: "#0E1712", isNew: false },
    { id: "sand", title: "Песок", dark: "#D4BEA0", light: "#836847", onDark: "#19140D", isNew: false },
    { id: "burgundy", title: "Бордо", dark: "#C88B9A", light: "#874455", onDark: "#180D10", isNew: false },
    // New accent palette
    { id: "lavender", title: "Лаванда", dark: "#BCA7E8", light: "#654EA3", onDark: "#151022", isNew: true },
    { id: "coral", title: "Коралл", dark: "#E89B96", light: "#B6554F", onDark: "#1D0E0D", isNew: true },
    { id: "jade", title: "Нефрит", dark: "#8CD1BC", light: "#2B7A64", onDark: "#0A1A15", isNew: true },
    { id: "amber", title: "Янтарь", dark: "#E5C185", light: "#9A722B", onDark: "#1C1408", isNew: true },
    { id: "sky", title: "Лазурь", dark: "#8EC8F6", light: "#286FA8", onDark: "#0A1722", isNew: true },
    { id: "crimson", title: "Рубин", dark: "#E07A8E", light: "#9E3048", onDark: "#1E0B0F", isNew: true },
    { id: "peach", title: "Персик", dark: "#F0B79E", light: "#A85E3E", onDark: "#1F120C", isNew: true },
    { id: "ice", title: "Лёд", dark: "#9CE0E8", light: "#2A7A85", onDark: "#09191B", isNew: true }
  ];

  const BACKGROUNDS = [
    { id: "default", title: "По теме", isLight: null, canvas: "", top: "" },
    { id: "pitch", title: "Угольный", isLight: false, canvas: "#000000", top: "#161318" },
    { id: "plum", title: "Слива", isLight: false, canvas: "#0E060C", top: "#3B1E32" },
    { id: "ocean", title: "Океан", isLight: false, canvas: "#060D16", top: "#17324D" },
    { id: "pine", title: "Хвоя", isLight: false, canvas: "#060F0B", top: "#163628" },
    { id: "cocoa", title: "Какао", isLight: false, canvas: "#120B08", top: "#382319" },
    { id: "violet", title: "Фиолет", isLight: false, canvas: "#0B0816", top: "#291D47" },
    { id: "graphite", title: "Асфальт", isLight: false, canvas: "#111317", top: "#282D36" },
    { id: "crimson", title: "Винный", isLight: false, canvas: "#14060A", top: "#421723" },
    { id: "cream", title: "Сливочный", isLight: true, canvas: "#F6F0E8", top: "#E6D9C7" },
    { id: "ice", title: "Ледяной", isLight: true, canvas: "#EEF3F8", top: "#D8E5F2" }
  ];

  const QUALITIES = [
    { id: "AUTO", label: "Авто", shortLabel: "Авто", hints: [] },
    { id: "1080p", label: "1080p Full HD", shortLabel: "1080p", hints: ["1080", "fhd", "fullhd", "bdrip", "web-dl"] },
    { id: "720p", label: "720p HD", shortLabel: "720p", hints: ["720", "hd"] },
    { id: "480p", label: "480p SD", shortLabel: "480p", hints: ["480", "sd"] },
    { id: "360p", label: "360p", shortLabel: "360p", hints: ["360"] }
  ];

  const AUDIO_PRESETS = [
    { id: "AUTO", label: "Авто", keywords: [] },
    { id: "DUB", label: "Дубляж", keywords: ["дубл", "dub", "пифагор", "мост", "рус"] },
    { id: "MULTI", label: "Многоголосый", keywords: ["многогол", "mvo", "tvshows", "jaskier", "newstudio"] },
    { id: "LOSTFILM", label: "LostFilm", keywords: ["lostfilm", "лостфильм"] },
    { id: "HDREZKA", label: "HDRezka", keywords: ["hdrezka", "резка", "rezka"] },
    { id: "RHS", label: "RHS", keywords: ["red head", "rhs", "ред хед"] },
    { id: "CUBIC", label: "Кубик", keywords: ["кубик", "kubik"] },
    { id: "ANILIBRIA", label: "АниЛибрия", keywords: ["anilibria", "анилибрия", "anidub", "анимаунт", "субт"] },
    { id: "ORIGINAL", label: "Оригинал", keywords: ["ориг", "orig", "sub", "субт", "eng"] }
  ];

  const SPEEDS = ["0.75", "1.0", "1.25", "1.5", "2.0"];

  const FILTERS = ["Все", "Топ 250", "Фильмы", "Сериалы", "Фантастика", "Драма", "Триллер", "Аниме", "Комедия"];

  const CURATED_CAST = {
    "258687": [
      { name: "Мэттью Макконахи", role: "Купер", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Matthew%20McConaughey%202025.jpg?width=240" },
      { name: "Энн Хэтэуэй", role: "Амелия Бренд", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Anne_Hathaway_at_the_2007_Deauville_American_Film_Festival-01A.jpg?width=240" },
      { name: "Джессика Честейн", role: "Мёрф", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Jessica_Chastain_2015.jpg?width=240" },
      { name: "Майкл Кейн", role: "Проф. Бренд", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Michael%20Caine%201967%20further%20crop.tif?width=240" },
      { name: "Мэтт Деймон", role: "Доктор Манн", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/MattDamon-byPhilipRomano2.jpg?width=240" }
    ],
    "4540126": [
      { name: "Тимоти Шаламе", role: "Пол Атрейдес", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Timoth%C3%A9e_Chalamet-63482_(cropped).jpg?width=240" },
      { name: "Зендея", role: "Чани", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Zendaya_-_2019_by_Glenn_Francis.jpg?width=240" },
      { name: "Ребекка Фергюсон", role: "Леди Джессика", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Rebecca_Ferguson_in_2018.jpg?width=240" },
      { name: "Хавьер Бардем", role: "Стилгар", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Javier_Bardem_at_Berlinale_2020_(cropped).jpg?width=240" },
      { name: "Остин Батлер", role: "Фейд-Раута", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Austin_Butler_2022.jpg?width=240" }
    ],
    "4664634": [
      { name: "Киллиан Мёрфи", role: "Оппенгеймер", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Cillian_Murphy-2014.jpg?width=240" },
      { name: "Эмили Блант", role: "Китти", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Emily_Blunt_SAG_Awards_2019.png?width=240" },
      { name: "Мэтт Деймон", role: "Лесли Гровс", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/MattDamon-byPhilipRomano2.jpg?width=240" },
      { name: "Роберт Дауни мл.", role: "Льюис Штраусс", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Robert_Downey_Jr_2014_Comic_Con_(cropped).jpg?width=240" }
    ],
    "447301": [
      { name: "Леонардо ДиКаприо", role: "Кобб", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Leonardo_DiCaprio_2014.jpg?width=240" },
      { name: "Том Харди", role: "Имс", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Tom_Hardy_by_Gage_Skidmore.jpg?width=240" },
      { name: "Марион Котийяр", role: "Мол", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Marion_Cotillard_at_2019_Cannes.jpg?width=240" },
      { name: "Киллиан Мёрфи", role: "Фишер", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Cillian_Murphy-2014.jpg?width=240" }
    ],
    "361": [
      { name: "Эдвард Нортон", role: "Рассказчик", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Edward_Norton_Shankbone_Metropolitan_Opera_2009.jpg?width=240" },
      { name: "Брэд Питт", role: "Тайлер Дёрден", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Brad_Pitt-69858.jpg?width=240" },
      { name: "Хелена Бонем Картер", role: "Марла Сингер", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Helena_Bonham_Carter_2011_AA.jpg?width=240" }
    ],
    "404900": [
      { name: "Брайан Крэнстон", role: "Уолтер Уайт", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Bryan_Cranston_at_the_2018_Berlin_Film_Festival_(cropped).jpg?width=240" },
      { name: "Аарон Пол", role: "Джесси Пинкман", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Aaron_Paul_by_Gage_Skidmore_3.jpg?width=240" },
      { name: "Боб Оденкёрк", role: "Сол Гудман", photoUrl: "https://commons.wikimedia.org/wiki/Special:FilePath/Bob_Odenkirk_by_Gage_Skidmore_2.jpg?width=240" }
    ]
  };

  const defaultState = {
    theme: "mauve",
    accent: "mauve",
    background: "default",
    perfProfile: "AUTO",
    winterMode: true,
    defaultQuality: "AUTO",
    defaultAudioPreset: "AUTO",
    defaultCustomVoiceover: "",
    defaultSpeed: "1.0",
    onboardingDone: false,
    basis: "WATCHED",
    aiModel: "KINO_AI",
    geminiApiKey: "",
    activeTab: "catalog",
    previousTab: "catalog",
    filter: "Все",
    searchQuery: "",
    spotlightIndex: 0,
    detailMovie: null,
    activePlayerMovie: null,
    miniPlayerVisible: false,
    watchedView: "LIST", // LIST | GRID
    watched: [],
    liked: [],
    favorites: [],
    recent: [],
    wishlist: [],
    wishlistFilter: "ALL",
    userRatings: {},
    progressMap: {},
    movieTimestamps: {},
    wishlistTimestamps: {},
    deletedMovies: {},
    deletedWishlist: {},
    pendingSync: false
  };

  function loadAuthSession() {
    try {
      const fromLocal = JSON.parse(localStorage.getItem(AUTH_STORAGE_KEY) || "null");
      if (fromLocal && fromLocal.uid && fromLocal.refreshToken) return fromLocal;
      const fromSession = JSON.parse(sessionStorage.getItem(AUTH_STORAGE_KEY) || "null");
      return fromSession && fromSession.uid && fromSession.refreshToken ? fromSession : null;
    } catch {
      return null;
    }
  }

  function saveAuthSession(session) {
    try {
      if (session) {
        if (deviceInfo.rememberDevice) {
          localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session));
          sessionStorage.removeItem(AUTH_STORAGE_KEY);
        } else {
          localStorage.removeItem(AUTH_STORAGE_KEY);
          sessionStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session));
        }
      } else {
        localStorage.removeItem(AUTH_STORAGE_KEY);
        sessionStorage.removeItem(AUTH_STORAGE_KEY);
      }
    } catch {
      // ignore
    }
  }

  let authSession = loadAuthSession();
  let deviceInfo = { deviceId: "", deviceName: "Этот ПК", platform: "Windows", rememberDevice: true };
  let syncState = {
    mode: authSession ? "IDLE" : "GUEST",
    lastSyncedAtMs: 0,
    error: ""
  };
  let authTab = "signin"; // signin | register | reset
  let authBusy = false;
  let authError = "";
  let authSuccess = "";
  let authEditingName = false;
  const authForm = { email: "", password: "", displayName: "", rememberDevice: true };
  let syncPushTimer = null;
  let syncInFlight = false;
  let localMutationRev = 0;
  let diskSaveTimer = null;

  let state = loadState();
  let isIncognitoMode = false;
  let isAlwaysOnTop = false;
  let onlineResults = [];
  let isSearchingOnline = false;
  let searchTimer = null;
  let activeModal = state.onboardingDone ? null : "onboarding";
  let aiPrompt = "";
  let aiResult = null;
  let aiLoading = false;
  let importDraft = "";
  let ocrLoading = false;
  let ocrError = "";

  // Live online recommendation state
  let liveRecCandidates = [];
  let liveRecReasons = {};
  let liveRecLoading = false;
  let liveRecRefreshSalt = 0;
  let lastLiveRecSig = "";
  let liveRecTimer = null;

  // In-App Updater state (backed by /api/update/* on local desktop server)
  let updateState = {
    currentVersion: "1.7.0",
    status: "IDLE",
    release: null,
    downloadProgress: 0,
    downloadedBytes: 0,
    totalBytes: 0,
    downloadedFilePath: "",
    errorMessage: "",
    statusHint: "",
    lastCheckedAtMs: 0,
    config: {
      sourceType: "AUTO",
      githubRepo: "aga28307-cmyk/mauve",
      customManifestUrl: "",
      autoCheckOnLaunch: true,
      autoDownload: true,
      dismissedVersion: ""
    }
  };
  let updateShowSettings = false;
  let updateForm = { githubRepo: "", customManifestUrl: "" };
  let updatePollTimer = null;

  function formatBytesMb(bytes) {
    const n = Number(bytes) || 0;
    if (n <= 0) return "0 МБ";
    const mb = n / (1024 * 1024);
    return mb >= 1 ? `${mb.toFixed(1)} МБ` : `${Math.round(n / 1024)} КБ`;
  }

  function applyUpdateSnapshot(snap) {
    if (!snap || typeof snap !== "object") return;
    updateState = { ...updateState, ...snap };
    if (snap.config) {
      updateForm.githubRepo = snap.config.githubRepo || "";
      updateForm.customManifestUrl = snap.config.customManifestUrl || "";
    }
    if (updateState.status === "DOWNLOADING") {
      if (!updatePollTimer) {
        updatePollTimer = setInterval(pollUpdateStatus, 500);
      }
    } else if (updatePollTimer) {
      clearInterval(updatePollTimer);
      updatePollTimer = null;
    }
    updateSidebar();
    renderUpdateBanner();
    if (activeModal === "updates") renderModal();
  }

  async function pollUpdateStatus() {
    try {
      const r = await fetch("/api/update/status");
      if (!r.ok) return;
      const snap = await r.json();
      applyUpdateSnapshot(snap);
    } catch {
      // ignore transient errors
    }
  }

  async function checkDesktopUpdates(silent = false) {
    if (!silent) {
      updateState = { ...updateState, status: "CHECKING", errorMessage: "", statusHint: "" };
      if (activeModal === "updates") renderModal();
    }
    try {
      const r = await fetch("/api/update/check", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ silent })
      });
      if (!r.ok) throw new Error(`HTTP ${r.status}`);
      const snap = await r.json();
      applyUpdateSnapshot(snap);
    } catch (err) {
      if (!silent) {
        updateState = {
          ...updateState,
          status: "ERROR",
          errorMessage: err?.message || "Не удалось проверить обновления"
        };
        if (activeModal === "updates") renderModal();
      }
    }
  }

  async function startDesktopUpdateDownload() {
    try {
      const r = await fetch("/api/update/download", { method: "POST" });
      const data = await r.json();
      if (!r.ok) throw new Error(data.error || "Ошибка скачивания");
      applyUpdateSnapshot(data);
    } catch (err) {
      updateState = { ...updateState, status: "ERROR", errorMessage: err?.message || "Ошибка скачивания" };
      if (activeModal === "updates") renderModal();
    }
  }

  async function cancelDesktopUpdateDownload() {
    try {
      const r = await fetch("/api/update/cancel", { method: "POST" });
      if (r.ok) applyUpdateSnapshot(await r.json());
    } catch {
      // ignore
    }
  }

  async function launchDesktopUpdateInstaller() {
    try {
      const r = await fetch("/api/update/install", { method: "POST" });
      const data = await r.json();
      if (!r.ok) throw new Error(data.error || "Не удалось запустить установщик");
      updateState = {
        ...updateState,
        statusHint: data.mode === "installer"
          ? "Закрываем Mauve и устанавливаем обновление… Приложение перезапустится автоматически."
          : "Страница загрузки открыта в браузере."
      };
      if (activeModal === "updates") renderModal();
    } catch (err) {
      updateState = { ...updateState, status: "ERROR", errorMessage: err?.message || "Ошибка запуска установщика" };
      if (activeModal === "updates") renderModal();
    }
  }

  async function saveDesktopUpdateConfig(patch, recheck = false) {
    try {
      const r = await fetch("/api/update/config", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(patch)
      });
      if (r.ok) applyUpdateSnapshot(await r.json());
      if (recheck) await checkDesktopUpdates(false);
    } catch {
      // ignore
    }
  }

  function renderUpdateBanner() {
    const el = document.getElementById("updateBanner");
    if (!el) return;
    const rel = updateState.release;
    const dismissed = updateState.config?.dismissedVersion;
    const isDownloading = updateState.status === "DOWNLOADING";
    const isReady = updateState.status === "READY_TO_INSTALL";
    const show =
      state.activeTab !== "player" &&
      rel &&
      (isReady || isDownloading || updateState.status === "AVAILABLE") &&
      (isReady || isDownloading || rel.isMandatory || dismissed !== rel.versionName);

    if (!show) {
      el.classList.add("hidden");
      el.innerHTML = "";
      return;
    }

    const pct = Math.round((Number(updateState.downloadProgress) || 0) * 100);
    el.classList.remove("hidden");
    el.innerHTML = `
      <div class="update-banner-left" style="flex:1;">
        <div class="update-banner-icon">${isReady ? "✓" : "↓"}</div>
        <div class="row-text" style="flex:1;min-width:0;">
          <div class="row-title">${
            isReady
              ? `Обновление готово · v${esc(updateState.currentVersion)} → v${esc(rel.versionName)}`
              : isDownloading
                ? `Загрузка обновления v${esc(rel.versionName)} · ${pct}%`
                : `Доступно обновление · v${esc(updateState.currentVersion)} → v${esc(rel.versionName)}`
          }</div>
          <div class="row-sub">${
            isReady
              ? "Установщик загружен автоматически — нажмите «Обновить»"
              : isDownloading
                ? `${formatBytesMb(updateState.downloadedBytes)}${updateState.totalBytes > 0 ? ` / ${formatBytesMb(updateState.totalBytes)}` : ""} · загружается автоматически`
                : "Нажмите, чтобы скачать и установить новую версию"
          }</div>
          ${isDownloading ? `<div class="update-progress-track" style="margin-top:6px;"><div class="update-progress-fill" style="width:${updateState.totalBytes > 0 ? pct : 35}%;"></div></div>` : ""}
        </div>
      </div>
      <div style="display:flex;align-items:center;gap:8px;flex-shrink:0;">
        ${
          isReady
            ? `<button class="btn-primary" style="height:34px;padding:0 16px;font-size:13px;" id="bannerInstallNowBtn">Обновить</button>`
            : isDownloading
              ? `<button class="btn-secondary" style="height:32px;padding:0 12px;font-size:12px;" id="bannerOpenUpdateBtn">Подробнее</button>`
              : `<button class="btn-primary" style="height:32px;padding:0 14px;font-size:12.5px;" id="bannerOpenUpdateBtn">Обновить</button>`
        }
        ${!rel.isMandatory && !isDownloading ? `<button style="color:var(--mauve-text-muted);padding:4px 8px;" id="bannerDismissUpdateBtn" title="Скрыть">✕</button>` : ""}
      </div>
    `;
    el.onclick = () => {
      activeModal = "updates";
      renderModal();
    };
    el.querySelector("#bannerInstallNowBtn")?.addEventListener("click", (e) => {
      e.stopPropagation();
      launchDesktopUpdateInstaller();
    });
    el.querySelector("#bannerOpenUpdateBtn")?.addEventListener("click", (e) => {
      e.stopPropagation();
      activeModal = "updates";
      renderModal();
    });
    el.querySelector("#bannerDismissUpdateBtn")?.addEventListener("click", (e) => {
      e.stopPropagation();
      saveDesktopUpdateConfig({ dismissedVersion: rel.versionName }, false);
    });
  }

  // Live resolved player streams, offline downloads & movie detail cast cache
  let playerStreams = [];
  let activeStreamId = null;
  let playerStreamsLoading = false;
  let playerStreamError = "";
  let currentStreamsKpId = null;
  let offlineDownloads = [];
  let offlineDownloadsTimer = null;
  let activeOfflinePlaybackItem = null;
  const movieDetailsCache = {};
  let movieDetailsLoadingKpId = null;
  let shareCopiedKpId = null;

  function formatBytesRu(bytes) {
    const b = Number(bytes) || 0;
    if (b <= 0) return "0 МБ";
    const mb = b / (1024 * 1024);
    if (mb >= 1024) return `${(mb / 1024).toFixed(2)} ГБ`;
    return `${Math.max(1, Math.round(mb))} МБ`;
  }

  function findDownloadForKpId(kpId) {
    const list = offlineDownloads.filter((d) => String(d.kpId) === String(kpId));
    return list.find((d) => d.status === "downloading")
      || list.find((d) => d.status === "completed")
      || list[0]
      || null;
  }

  async function fetchPcDownloads(silent = false) {
    try {
      const r = await fetch("/api/downloads");
      if (!r.ok) return;
      const data = await r.json();
      offlineDownloads = Array.isArray(data.downloads) ? data.downloads : [];
      const badge = document.getElementById("badgeDownloads");
      if (badge) {
        const doneCnt = offlineDownloads.filter((d) => d.status === "completed").length;
        const activeCnt = offlineDownloads.filter((d) => d.status === "downloading").length;
        badge.textContent = activeCnt > 0 ? `${doneCnt}+${activeCnt}` : String(doneCnt);
      }
      const hasActive = offlineDownloads.some((d) => d.status === "downloading");
      if (hasActive && !offlineDownloadsTimer) {
        offlineDownloadsTimer = setInterval(() => fetchPcDownloads(false), 1500);
      } else if (!hasActive && offlineDownloadsTimer) {
        clearInterval(offlineDownloadsTimer);
        offlineDownloadsTimer = null;
      }
      if (!silent && (state.activeTab === "downloads" || state.activeTab === "detail")) {
        render();
      }
    } catch { /* ignore */ }
  }

  async function startPcDownload(movie, quality = 720) {
    if (!movie?.kpId) return;
    try {
      const r = await fetch("/api/downloads/start", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          kpId: movie.kpId,
          title: movie.title,
          posterUrl: movie.posterUrl,
          quality
        })
      });
      const data = await r.json().catch(() => ({}));
      if (!r.ok) {
        alert(data.error || "Не удалось начать загрузку фильма");
        return;
      }
      await fetchPcDownloads(false);
    } catch {
      alert("Не удалось связаться с сервером загрузок Mauve");
    }
  }

  async function cancelPcDownload(id) {
    try {
      await fetch("/api/downloads/cancel", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ id })
      });
      await fetchPcDownloads(false);
    } catch { /* ignore */ }
  }

  async function deletePcDownload(id) {
    try {
      await fetch(`/api/downloads/${encodeURIComponent(id)}`, { method: "DELETE" });
      if (activeOfflinePlaybackItem?.id === id) activeOfflinePlaybackItem = null;
      await fetchPcDownloads(false);
    } catch { /* ignore */ }
  }

  function playOfflineDownloadPc(item) {
    if (!item || item.status !== "completed") return;
    activeOfflinePlaybackItem = item;
    const movie = CURATED.find((m) => String(m.kpId) === String(item.kpId)) || {
      kpId: item.kpId,
      title: item.title,
      posterUrl: item.posterUrl,
      mediaType: "FILM",
      genres: ["Офлайн"]
    };
    state.activePlayerMovie = movie;
    state.miniPlayerVisible = false;
    state.activeTab = "player";
    render(true);
  }

  function activeOwnerKey() {
    return authSession?.uid || "guest";
  }

  function extractUserPayload(s) {
    return {
      watched: s.watched || [],
      liked: s.liked || [],
      favorites: s.favorites || [],
      recent: s.recent || [],
      wishlist: s.wishlist || [],
      userRatings: s.userRatings || {},
      progressMap: s.progressMap || {},
      movieTimestamps: s.movieTimestamps || {},
      wishlistTimestamps: s.wishlistTimestamps || {},
      deletedMovies: s.deletedMovies || {},
      deletedWishlist: s.deletedWishlist || {},
      pendingSync: Boolean(s.pendingSync)
    };
  }

  function loadOwnerData(ownerId) {
    try {
      const saved = JSON.parse(localStorage.getItem(OWNER_DATA_PREFIX + ownerId) || "null");
      return saved || null;
    } catch {
      return null;
    }
  }

  function saveOwnerData(ownerId, payload) {
    try {
      localStorage.setItem(OWNER_DATA_PREFIX + ownerId, JSON.stringify(payload));
    } catch {
      // ignore quota errors
    }
    clearTimeout(diskSaveTimer);
    diskSaveTimer = setTimeout(() => {
      fetch("/api/sync/local-save", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ownerId, payload })
      }).catch(() => {});
    }, 350);
  }

  function repairLegacyMovie(movie) {
    if (!movie || !movie.kpId) return movie;
    const t = String(movie.title || "").trim().toLowerCase();
    let fixedId = null;
    if (movie.kpId === "1048334" && (t.includes("дюна") || t.includes("dune"))) fixedId = "4540126";
    else if ((movie.kpId === "1309570" || movie.kpId === "1008445") && (t.includes("аркейн") || t.includes("arcane"))) fixedId = "4445150";
    else if (movie.kpId === "5079095" && (t.includes("слово пацана") || t.includes("slovo patsana"))) fixedId = "5304403";
    if (!fixedId) return movie;
    const curated = CURATED.find((c) => c.kpId === fixedId);
    if (curated) return { ...curated };
    return {
      ...movie,
      kpId: fixedId,
      posterUrl: `https://st.kp.yandex.net/images/film_big/${fixedId}.jpg`
    };
  }

  function repairStateLegacyMovies(st) {
    if (!st || typeof st !== "object") return st;
    const dedupe = (arr) => {
      const seen = new Set();
      return (Array.isArray(arr) ? arr : [])
        .map(repairLegacyMovie)
        .filter((m) => {
          if (!m || !m.kpId || seen.has(m.kpId)) return false;
          seen.add(m.kpId);
          return true;
        });
    };
    st.watched = dedupe(st.watched);
    st.liked = dedupe(st.liked);
    st.favorites = dedupe(st.favorites);
    st.recent = dedupe(st.recent);
    if (Array.isArray(st.wishlist)) {
      st.wishlist = st.wishlist.map((w) => {
        if (!w || !w.movie) return w;
        const fixed = repairLegacyMovie({ ...w.movie, title: w.movie.title || w.rawTitle });
        return fixed && fixed.kpId !== w.movie.kpId ? { ...w, movie: fixed } : w;
      });
    }
    return st;
  }

  function loadState() {
    try {
      const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || "null");
      const base = saved ? { ...defaultState, ...saved } : { ...defaultState };
      const ownerId = authSession?.uid || "guest";
      const ownerSaved = loadOwnerData(ownerId);
      if (ownerSaved) {
        return repairStateLegacyMovies({ ...base, ...ownerSaved });
      }
      if (ownerId !== "guest") {
        // Fresh account space until first cloud pull finishes
        return {
          ...base,
          watched: [],
          liked: [],
          favorites: [],
          recent: [],
          wishlist: [],
          userRatings: {},
          progressMap: {},
          movieTimestamps: {},
          wishlistTimestamps: {},
          deletedMovies: {},
          deletedWishlist: {},
          pendingSync: false
        };
      }
      return repairStateLegacyMovies(base);
    } catch {
      return { ...defaultState };
    }
  }

  function saveState() {
    try {
      const payload = extractUserPayload(state);
      saveOwnerData(activeOwnerKey(), payload);
      localStorage.setItem(STORAGE_KEY, JSON.stringify({
        theme: state.theme,
        accent: state.accent,
        background: state.background || "default",
        winterMode: state.winterMode,
        defaultQuality: state.defaultQuality || "AUTO",
        defaultAudioPreset: state.defaultAudioPreset || "AUTO",
        defaultCustomVoiceover: state.defaultCustomVoiceover || "",
        defaultSpeed: state.defaultSpeed || "1.0",
        onboardingDone: state.onboardingDone,
        basis: state.basis,
        aiModel: state.aiModel,
        geminiApiKey: state.geminiApiKey,
        watchedView: state.watchedView,
        ...(activeOwnerKey() === "guest" ? payload : {})
      }));
    } catch {
      // ignore quota errors
    }
  }

  function markMovieMutated(kpId) {
    if (!kpId) return;
    const now = Date.now();
    state.movieTimestamps = { ...(state.movieTimestamps || {}), [kpId]: now };
    const hasSignal =
      state.favorites.some((m) => m.kpId === kpId) ||
      state.liked.some((m) => m.kpId === kpId) ||
      state.watched.some((m) => m.kpId === kpId) ||
      state.recent.some((m) => m.kpId === kpId) ||
      Boolean(state.userRatings?.[kpId]);
    const nextDeleted = { ...(state.deletedMovies || {}) };
    if (hasSignal) delete nextDeleted[kpId];
    else nextDeleted[kpId] = now;
    state.deletedMovies = nextDeleted;
    state.pendingSync = true;
    scheduleCloudPush();
  }

  function markWishlistMutated(itemId, deleted = false) {
    if (!itemId) return;
    const now = Date.now();
    state.wishlistTimestamps = { ...(state.wishlistTimestamps || {}), [itemId]: now };
    const nextDeleted = { ...(state.deletedWishlist || {}) };
    if (deleted) nextDeleted[itemId] = now;
    else delete nextDeleted[itemId];
    state.deletedWishlist = nextDeleted;
    state.pendingSync = true;
    scheduleCloudPush();
  }

  function setUserRating(movie, score) {
    if (!movie) return;
    const next = { ...(state.userRatings || {}) };
    if (score && score >= 1 && score <= 10) next[movie.kpId] = score;
    else delete next[movie.kpId];
    state.userRatings = next;
    markMovieMutated(movie.kpId);
    saveState();
    render();
  }

  // ========================
  // Cloud Sync Engine (100% Compatible with Mauve Android Firestore Schema)
  // ========================

  function buildCloudMovieRecords() {
    const byId = new Map();
    const putMeta = (m) => {
      if (!m || !m.kpId) return;
      if (!byId.has(m.kpId)) byId.set(m.kpId, m);
    };
    state.favorites.forEach(putMeta);
    state.liked.forEach(putMeta);
    state.watched.forEach(putMeta);
    state.recent.forEach(putMeta);
    Object.keys(state.userRatings || {}).forEach((kpId) => {
      if (!byId.has(kpId)) {
        const found = findMovieAny(kpId);
        if (found) byId.set(kpId, found);
      }
    });
    Object.keys(state.deletedMovies || {}).forEach((kpId) => {
      if (!byId.has(kpId)) {
        const found = findMovieAny(kpId) || { kpId, title: `Фильм #${kpId}`, mediaType: "FILM", genres: [] };
        byId.set(kpId, found);
      }
    });

    const favIds = new Set(state.favorites.map((m) => m.kpId));
    const likedIds = new Set(state.liked.map((m) => m.kpId));
    const watchedIds = new Set(state.watched.map((m) => m.kpId));
    const recentIdx = new Map(state.recent.map((m, idx) => [m.kpId, idx]));
    const now = Date.now();
    const out = [];

    for (const [kpId, m] of byId.entries()) {
      const rIdx = recentIdx.get(kpId);
      const isFav = favIds.has(kpId);
      const isLiked = likedIds.has(kpId);
      const isWatched = watchedIds.has(kpId);
      const uRating = Number(state.userRatings?.[kpId]) || 0;
      const lastPlayedAtMs = rIdx !== undefined ? Math.max(1, (state.movieTimestamps?.[kpId] || now) - rIdx * 1000) : 0;
      const hasAny = isFav || isLiked || isWatched || uRating > 0 || lastPlayedAtMs > 0;
      const deletedTs = state.deletedMovies?.[kpId] || 0;
      const updatedAtMs = Math.max(1, state.movieTimestamps?.[kpId] || deletedTs || now);

      out.push({
        kpId,
        title: m.title || `Фильм #${kpId}`,
        originalTitle: m.originalTitle || "",
        year: Number(m.year) || 0,
        ratingKp: Number(m.ratingKp) || 0,
        mediaType: m.mediaType === "SERIES" ? "SERIES" : "FILM",
        genres: Array.isArray(m.genres) ? m.genres.slice(0, 10) : [],
        posterUrl: m.posterUrl || `https://st.kp.yandex.net/images/film_big/${kpId}.jpg`,
        isFavorite: isFav,
        isLiked,
        isWatched,
        watchedAtLabel: isWatched ? "Просмотрено" : "",
        userRating: uRating,
        lastPlayedAtMs,
        updatedAtMs,
        isDeleted: !hasAny
      });
    }
    return out;
  }

  function buildCloudWishlistRecords() {
    const out = [];
    const now = Date.now();
    const activeIds = new Set();
    for (const w of state.wishlist || []) {
      activeIds.add(w.id);
      out.push({
        itemId: w.id,
        rawTitle: w.rawTitle || w.movie?.title || "Фильм",
        isCompleted: Boolean(w.completed),
        matchedKpId: w.movie?.kpId || "",
        matchedTitle: w.movie?.title || "",
        matchedYear: Number(w.movie?.year) || 0,
        matchedRatingKp: Number(w.movie?.ratingKp) || 0,
        matchedMediaType: w.movie?.mediaType === "SERIES" ? "SERIES" : "FILM",
        matchedPosterUrl: w.movie?.posterUrl || "",
        updatedAtMs: Math.max(1, state.wishlistTimestamps?.[w.id] || now),
        isDeleted: false
      });
    }
    for (const [itemId, deletedTs] of Object.entries(state.deletedWishlist || {})) {
      if (activeIds.has(itemId)) continue;
      out.push({
        itemId,
        rawTitle: "Удалено",
        isCompleted: false,
        matchedKpId: "",
        matchedTitle: "",
        matchedYear: 0,
        matchedRatingKp: 0,
        matchedMediaType: "FILM",
        matchedPosterUrl: "",
        updatedAtMs: Math.max(1, Number(deletedTs) || now),
        isDeleted: true
      });
    }
    return out;
  }

  function buildCloudProgressRecords() {
    const out = [];
    for (const [kpId, p] of Object.entries(state.progressMap || {})) {
      if (!p) continue;
      out.push({
        kpId,
        positionSeconds: Math.max(0, Math.floor(Number(p.positionSeconds) || 0)),
        durationSeconds: Math.max(0, Math.floor(Number(p.durationSeconds) || 0)),
        updatedAtMs: Math.max(1, Math.floor(Number(p.updatedAtMs) || Date.now())),
        isDeleted: Boolean(p.isDeleted)
      });
    }
    return out;
  }

  async function ensureFreshToken() {
    if (!authSession) return null;
    if (authSession.idToken && authSession.expiresAtMs && Date.now() < authSession.expiresAtMs - 30_000) {
      return authSession.idToken;
    }
    const resp = await fetch("/api/auth/refresh", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken: authSession.refreshToken })
    });
    const data = await resp.json();
    if (!resp.ok || !data.idToken) {
      throw new Error(data.error || "Сессия истекла. Войдите снова.");
    }
    authSession = {
      ...authSession,
      idToken: data.idToken,
      refreshToken: data.refreshToken || authSession.refreshToken,
      expiresAtMs: data.expiresAtMs
    };
    saveAuthSession(authSession);
    return authSession.idToken;
  }

  function movieFromCloudRecord(rec) {
    const repaired = repairLegacyMovie({
      kpId: rec.kpId,
      title: rec.title || "",
      originalTitle: rec.originalTitle || "",
      year: Number(rec.year) || 0,
      ratingKp: Number(rec.ratingKp) || 0,
      mediaType: rec.mediaType === "SERIES" ? "SERIES" : "FILM",
      genres: Array.isArray(rec.genres) && rec.genres.length ? rec.genres : [rec.mediaType === "SERIES" ? "Сериал" : "Фильм"],
      posterUrl: rec.posterUrl || `https://st.kp.yandex.net/images/film_big/${rec.kpId}.jpg`,
      synopsis: "Синхронизировано из облака Mauve."
    });
    const curated = CURATED.find((c) => c.kpId === repaired.kpId);
    if (curated) return curated;
    return {
      ...repaired,
      title: repaired.title || `Фильм #${repaired.kpId}`
    };
  }

  function applyMergedCloudSnapshot(remote) {
    const localMoviesMap = new Map(buildCloudMovieRecords().map((r) => [r.kpId, r]));
    const remoteMoviesMap = new Map((remote.movies || []).map((r) => [r.kpId, r]));
    const allMovieIds = new Set([...localMoviesMap.keys(), ...remoteMoviesMap.keys()]);

    const finalFav = [];
    const finalLiked = [];
    const finalWatched = [];
    const finalRecent = [];
    const finalRatings = {};
    const finalMovieTs = {};
    const finalDeletedMovies = {};
    const moviesToPush = [];

    for (const kpId of allMovieIds) {
      const loc = localMoviesMap.get(kpId);
      const rem = remoteMoviesMap.get(kpId);
      let chosen;
      let needsPush = false;

      if (!loc) {
        chosen = rem;
      } else if (!rem) {
        chosen = loc;
        needsPush = true;
      } else if (loc.updatedAtMs > rem.updatedAtMs) {
        chosen = { ...rem, ...loc };
        needsPush = true;
      } else if (rem.updatedAtMs > loc.updatedAtMs) {
        chosen = { ...loc, ...rem };
      } else {
        // Tie-breaker: union positive signals
        chosen = {
          ...rem,
          isFavorite: Boolean(loc.isFavorite || rem.isFavorite),
          isLiked: Boolean(loc.isLiked || rem.isLiked),
          isWatched: Boolean(loc.isWatched || rem.isWatched),
          userRating: Math.max(Number(loc.userRating) || 0, Number(rem.userRating) || 0),
          lastPlayedAtMs: Math.max(Number(loc.lastPlayedAtMs) || 0, Number(rem.lastPlayedAtMs) || 0),
          isDeleted: Boolean(loc.isDeleted && rem.isDeleted)
        };
        if (
          chosen.isFavorite !== rem.isFavorite ||
          chosen.isLiked !== rem.isLiked ||
          chosen.isWatched !== rem.isWatched ||
          chosen.userRating !== (Number(rem.userRating) || 0)
        ) {
          needsPush = true;
        }
      }

      finalMovieTs[kpId] = chosen.updatedAtMs;
      if (needsPush) moviesToPush.push(chosen);
      if (chosen.isDeleted) {
        finalDeletedMovies[kpId] = chosen.updatedAtMs;
        continue;
      }
      const m = movieFromCloudRecord(chosen);
      if (chosen.isFavorite) finalFav.push({ m, ts: chosen.updatedAtMs });
      if (chosen.isLiked) finalLiked.push({ m, ts: chosen.updatedAtMs });
      if (chosen.isWatched) finalWatched.push({ m, ts: chosen.updatedAtMs });
      if (chosen.lastPlayedAtMs > 0) finalRecent.push({ m, ts: chosen.lastPlayedAtMs });
      if (chosen.userRating >= 1 && chosen.userRating <= 10) finalRatings[kpId] = chosen.userRating;
    }

    // Wishlist LWW + tombstones
    const localWlMap = new Map(buildCloudWishlistRecords().map((w) => [w.itemId, w]));
    const remoteWlMap = new Map((remote.wishlist || []).map((w) => [w.itemId, w]));
    const allWlIds = new Set([...localWlMap.keys(), ...remoteWlMap.keys()]);
    const finalWl = [];
    const finalWlTs = {};
    const finalDeletedWl = {};
    const wishlistToPush = [];

    for (const itemId of allWlIds) {
      const loc = localWlMap.get(itemId);
      const rem = remoteWlMap.get(itemId);
      let chosen;
      let needsPush = false;
      if (!loc) chosen = rem;
      else if (!rem) { chosen = loc; needsPush = true; }
      else if (loc.updatedAtMs > rem.updatedAtMs) { chosen = loc; needsPush = true; }
      else if (rem.updatedAtMs > loc.updatedAtMs) { chosen = rem; }
      else {
        chosen = { ...rem, isCompleted: Boolean(loc.isCompleted || rem.isCompleted), isDeleted: Boolean(loc.isDeleted && rem.isDeleted) };
        if (chosen.isCompleted !== rem.isCompleted) needsPush = true;
      }
      finalWlTs[itemId] = chosen.updatedAtMs;
      if (needsPush) wishlistToPush.push(chosen);
      if (chosen.isDeleted) {
        finalDeletedWl[itemId] = chosen.updatedAtMs;
        continue;
      }
      const matchedRaw = chosen.matchedKpId
        ? (CURATED.find((c) => c.kpId === chosen.matchedKpId) || {
            kpId: chosen.matchedKpId,
            title: chosen.matchedTitle || chosen.rawTitle,
            year: chosen.matchedYear || 0,
            ratingKp: chosen.matchedRatingKp || 0,
            mediaType: chosen.matchedMediaType || "FILM",
            genres: [chosen.matchedMediaType === "SERIES" ? "Сериал" : "Фильм"],
            posterUrl: chosen.matchedPosterUrl || `https://st.kp.yandex.net/images/film_big/${chosen.matchedKpId}.jpg`
          })
        : null;
      const matched = matchedRaw ? repairLegacyMovie(matchedRaw) : null;
      finalWl.push({
        ts: chosen.updatedAtMs,
        item: {
          id: chosen.itemId,
          rawTitle: chosen.rawTitle || matched?.title || "Фильм",
          completed: Boolean(chosen.isCompleted),
          searching: false,
          movie: matched
        }
      });
    }

    // Progress LWW + 15s clock skew protection
    const localProgMap = new Map(buildCloudProgressRecords().map((p) => [p.kpId, p]));
    const remoteProgMap = new Map((remote.progress || []).map((p) => [p.kpId, p]));
    const allProgIds = new Set([...localProgMap.keys(), ...remoteProgMap.keys()]);
    const finalProg = {};
    const progressToPush = [];
    for (const kpId of allProgIds) {
      const loc = localProgMap.get(kpId);
      const rem = remoteProgMap.get(kpId);
      let chosen;
      let needsPush = false;
      if (!loc) chosen = rem;
      else if (!rem) { chosen = loc; needsPush = true; }
      else if (loc.isDeleted !== rem.isDeleted) {
        if (loc.updatedAtMs >= rem.updatedAtMs) { chosen = loc; needsPush = true; }
        else chosen = rem;
      } else if (!loc.isDeleted && Math.abs(loc.updatedAtMs - rem.updatedAtMs) <= 15000) {
        if (loc.positionSeconds > rem.positionSeconds) { chosen = loc; needsPush = true; }
        else chosen = rem;
      } else if (loc.updatedAtMs > rem.updatedAtMs) {
        chosen = loc; needsPush = true;
      } else {
        chosen = rem;
      }
      finalProg[kpId] = chosen;
      if (needsPush) progressToPush.push(chosen);
    }

    // Profile merge
    let profileToPush = null;
    if (remote.profile && authSession) {
      const remoteName = remote.profile.displayName || "";
      if (remoteName && !authSession.displayName) {
        authSession = { ...authSession, displayName: remoteName };
        saveAuthSession(authSession);
      }
    } else if (authSession) {
      profileToPush = {
        email: authSession.email,
        displayName: authSession.displayName || "",
        createdAtMs: authSession.createdAtMs || Date.now(),
        updatedAtMs: Date.now()
      };
    }

    state.favorites = finalFav.sort((a, b) => b.ts - a.ts).map((x) => x.m);
    state.liked = finalLiked.sort((a, b) => b.ts - a.ts).map((x) => x.m);
    state.watched = finalWatched.sort((a, b) => b.ts - a.ts).map((x) => x.m);
    state.recent = finalRecent.sort((a, b) => b.ts - a.ts).slice(0, 12).map((x) => x.m);
    state.userRatings = finalRatings;
    state.wishlist = finalWl.sort((a, b) => b.ts - a.ts).map((x) => x.item);
    state.progressMap = finalProg;
    state.movieTimestamps = finalMovieTs;
    state.wishlistTimestamps = finalWlTs;
    state.deletedMovies = finalDeletedMovies;
    state.deletedWishlist = finalDeletedWl;

    return { profileToPush, moviesToPush, wishlistToPush, progressToPush };
  }

  function scheduleCloudPush() {
    if (!authSession) return;
    clearTimeout(syncPushTimer);
    syncPushTimer = setTimeout(() => {
      syncWithCloud(true);
    }, 750);
  }

  let mountedPlayerSignature = "";

  function isFullscreenActive() {
    return Boolean(document.fullscreenElement || document.webkitFullscreenElement);
  }

  function updatePlayerButtonsInPlace() {
    const movie = state.activePlayerMovie;
    if (!movie) return;
    const isLiked = state.liked.some((m) => m.kpId === movie.kpId);
    const isWatched = state.watched.some((m) => m.kpId === movie.kpId);
    const isFav = state.favorites.some((m) => m.kpId === movie.kpId);
    const isInWl = state.wishlist.some((w) => w.movie?.kpId === movie.kpId);

    const likeBtn = document.getElementById("playerLikeBtn");
    if (likeBtn) {
      likeBtn.classList.toggle("active", isLiked);
      likeBtn.textContent = isLiked ? "♥ Нравится" : "♡ Лайк";
    }
    const watchedBtn = document.getElementById("playerWatchedBtn");
    if (watchedBtn) {
      watchedBtn.classList.toggle("active", isWatched);
      watchedBtn.textContent = isWatched ? "✓ Просмотрено" : "Отметить просмотр";
    }
    const wlBtn = document.getElementById("playerWishlistBtn");
    if (wlBtn) {
      wlBtn.classList.toggle("active", isInWl);
      wlBtn.textContent = isInWl ? "В желаниях" : "В желания";
    }
    const favBtn = document.getElementById("playerFavBtn");
    if (favBtn) {
      favBtn.classList.toggle("active", isFav);
      favBtn.textContent = isFav ? "В избранном" : "Сохранить";
    }
  }

  function getPersistentPlayerDock() {
    let dock = document.getElementById("persistentPlayerDock");
    if (!dock) {
      dock = document.createElement("div");
      dock.id = "persistentPlayerDock";
      dock.style.cssText = "position:fixed;width:1px;height:1px;opacity:0;pointer-events:none;overflow:hidden;left:-9999px;top:-9999px;";
      document.body.appendChild(dock);
    }
    return dock;
  }

  function parkLivePlayerIframe() {
    const existing = document.getElementById("playerIframe");
    if (existing && existing.parentElement && existing.parentElement.id !== "persistentPlayerDock") {
      getPersistentPlayerDock().appendChild(existing);
    }
  }

  function destroyParkedPlayerIframe() {
    const dock = document.getElementById("persistentPlayerDock");
    if (dock) dock.innerHTML = "";
    mountedPlayerSignature = "";
  }

  function isSafeStreamUrl(url, allowRelative = false) {
    if (typeof url !== "string") return false;
    const trimmed = url.trim();
    if (!trimmed) return false;
    if (allowRelative && trimmed.startsWith("/player-frame?")) return true;
    try {
      const u = new URL(trimmed);
      return u.protocol === "https:";
    } catch {
      return false;
    }
  }

  async function syncWithCloud(silent = false) {
    if (!authSession || syncInFlight) return;
    syncInFlight = true;
    const startRev = localMutationRev;
    syncState = { ...syncState, mode: "SYNCING", error: "" };
    updateSidebar();
    if (activeModal === "account") renderModal();

    try {
      const idToken = await ensureFreshToken();
      const pullResp = await fetch("/api/sync/pull", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ idToken, uid: authSession.uid })
      });
      const remote = await pullResp.json();
      if (!pullResp.ok) throw new Error(remote.error || "Ошибка чтения из облака");

      const { profileToPush, moviesToPush, wishlistToPush, progressToPush } = applyMergedCloudSnapshot(remote);

      if (profileToPush || moviesToPush.length || wishlistToPush.length || progressToPush.length || state.pendingSync) {
        const pushResp = await fetch("/api/sync/push", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            idToken,
            uid: authSession.uid,
            profile: profileToPush,
            movies: moviesToPush,
            wishlist: wishlistToPush,
            progress: progressToPush
          })
        });
        const pushData = await pushResp.json();
        if (!pushResp.ok) throw new Error(pushData.error || "Ошибка записи в облако");
      }

      if (localMutationRev === startRev) {
        state.pendingSync = false;
        syncState = { mode: "SYNCED", lastSyncedAtMs: Date.now(), error: "" };
      } else {
        state.pendingSync = true;
        syncState = { mode: "OFFLINE_PENDING", lastSyncedAtMs: Date.now(), error: "" };
      }
      saveState();
      if (!silent && activeModal === "account") authSuccess = "Синхронизация завершена.";
    } catch (err) {
      syncState = {
        mode: "OFFLINE_PENDING",
        lastSyncedAtMs: syncState.lastSyncedAtMs,
        error: err?.message || "Офлайн-режим: данные сохранены локально"
      };
      if (!silent && activeModal === "account") authError = syncState.error;
    } finally {
      syncInFlight = false;
      if (localMutationRev !== startRev && authSession) {
        scheduleCloudPush();
      }
      // Never tear down the live player iframe (or active fullscreen video) during background cloud sync!
      if (state.activeTab === "player" || isFullscreenActive()) {
        updateSidebar();
        updatePlayerButtonsInPlace();
        if (activeModal === "account") renderModal();
      } else {
        render();
      }
    }
  }

  function mergeGuestIntoCurrentState(guestPayload) {
    if (!guestPayload) return;
    const now = Date.now();
    const mergeList = (target, incoming) => {
      const seen = new Set(target.map((m) => m.kpId));
      return [...target, ...(incoming || []).filter((m) => m && m.kpId && !seen.has(m.kpId))];
    };
    state.favorites = mergeList(state.favorites, guestPayload.favorites);
    state.liked = mergeList(state.liked, guestPayload.liked);
    state.watched = mergeList(state.watched, guestPayload.watched);
    state.recent = mergeList(state.recent, guestPayload.recent).slice(0, 12);
    state.userRatings = { ...(guestPayload.userRatings || {}), ...(state.userRatings || {}) };
    const wlSeen = new Set(state.wishlist.map((w) => w.id));
    state.wishlist = [...state.wishlist, ...(guestPayload.wishlist || []).filter((w) => w && !wlSeen.has(w.id))];
    for (const m of [...state.favorites, ...state.liked, ...state.watched, ...state.recent]) {
      if (!state.movieTimestamps[m.kpId]) state.movieTimestamps[m.kpId] = now;
    }
    state.pendingSync = true;
  }

  async function handleAuthSubmit(mode) {
    authBusy = true;
    authError = "";
    authSuccess = "";
    renderModal();

    try {
      if (mode === "reset") {
        const r = await fetch("/api/auth/reset", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ email: authForm.email })
        });
        const d = await r.json();
        if (!r.ok) throw new Error(d.error || "Не удалось отправить письмо.");
        authSuccess = `Письмо для сброса пароля отправлено на ${authForm.email.trim()}.`;
        authBusy = false;
        renderModal();
        return;
      }

      const endpoint = mode === "register" ? "/api/auth/register" : "/api/auth/signin";
      const r = await fetch(endpoint, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          email: authForm.email,
          password: authForm.password,
          displayName: authForm.displayName,
          rememberDevice: Boolean(authForm.rememberDevice)
        })
      });
      const d = await r.json();
      if (!r.ok || !d.user) throw new Error(d.error || "Ошибка авторизации.");

      if (d.device) deviceInfo = d.device;
      const guestData = activeOwnerKey() === "guest" ? extractUserPayload(state) : null;
      authSession = { ...d.user, createdAtMs: Date.now() };
      saveAuthSession(authForm.rememberDevice ? authSession : null);

      // Switch to this user's isolated local store + merge guest items if first sign-in
      const existingOwner = loadOwnerData(authSession.uid) || d.ownerData || null;
      if (existingOwner) {
        state = { ...state, ...existingOwner };
      } else {
        state = {
          ...state,
          watched: [],
          liked: [],
          favorites: [],
          recent: [],
          wishlist: [],
          userRatings: {},
          progressMap: {},
          movieTimestamps: {},
          wishlistTimestamps: {},
          deletedMovies: {},
          deletedWishlist: {},
          pendingSync: true
        };
      }
      if (guestData) mergeGuestIntoCurrentState(guestData);
      saveState();

      authForm.password = "";
      authSuccess = mode === "register"
        ? "Аккаунт создан. Синхронизируем данные с облаком…"
        : "Вход выполнен. Синхронизируем данные с облаком…";
      authBusy = false;
      render();
      await syncWithCloud(false);
    } catch (err) {
      authError = err?.message || "Ошибка авторизации.";
      authBusy = false;
      renderModal();
    }
  }

  async function handleUpdateDisplayName(newName) {
    if (!authSession) return;
    authBusy = true;
    authError = "";
    authSuccess = "";
    renderModal();
    try {
      const idToken = await ensureFreshToken();
      const r = await fetch("/api/auth/profile", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ idToken, displayName: newName })
      });
      const d = await r.json();
      if (!r.ok) throw new Error(d.error || "Не удалось обновить имя.");
      authSession = { ...authSession, displayName: d.displayName };
      saveAuthSession(authSession);
      await fetch("/api/sync/push", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          idToken,
          uid: authSession.uid,
          profile: {
            email: authSession.email,
            displayName: authSession.displayName,
            createdAtMs: authSession.createdAtMs || Date.now(),
            updatedAtMs: Date.now()
          }
        })
      });
      authEditingName = false;
      authSuccess = "Имя профиля обновлено.";
    } catch (err) {
      authError = err?.message || "Ошибка обновления имени.";
    } finally {
      authBusy = false;
      render();
    }
  }

  async function handleToggleRememberDevice() {
    if (!authSession) return;
    const nextVal = !deviceInfo.rememberDevice;
    deviceInfo = { ...deviceInfo, rememberDevice: nextVal };
    saveAuthSession(nextVal ? authSession : null);
    try {
      const r = await fetch("/api/auth/remember", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ rememberDevice: nextVal, session: nextVal ? authSession : null })
      });
      const d = await r.json();
      if (d?.device) deviceInfo = d.device;
      authSuccess = nextVal
        ? `Устройство «${deviceInfo.deviceName}» запомнено для автоматического входа.`
        : "Автоматический вход на этом устройстве отключён.";
    } catch {
      // keep local state
    }
    renderModal();
  }

  async function restoreRememberedDeviceSession() {
    try {
      const r = await fetch("/api/auth/session");
      if (!r.ok) return;
      const d = await r.json();
      if (d.device) {
        deviceInfo = d.device;
        authForm.rememberDevice = d.device.rememberDevice !== false;
      }
      if (d.session && d.session.uid) {
        authSession = d.session;
        saveAuthSession(d.device?.rememberDevice !== false ? authSession : null);
        const ownerData = loadOwnerData(authSession.uid) || d.ownerData || null;
        if (ownerData) {
          state = { ...state, ...ownerData };
        }
        syncState = { ...syncState, mode: "IDLE" };
        render();
        await syncWithCloud(true);
      } else if (!authSession && d.ownerData) {
        // Restore guest local cache from disk if WebView2 port changed
        state = { ...state, ...d.ownerData };
        render();
      }
    } catch {
      // offline or startup error
    }
  }

  function handleSignOut(switchAccount = false) {
    clearTimeout(syncPushTimer);
    authSession = null;
    saveAuthSession(null);
    fetch("/api/auth/logout", { method: "POST" }).catch(() => {});
    syncState = { mode: "GUEST", lastSyncedAtMs: 0, error: "" };
    authEditingName = false;
    authError = "";
    authSuccess = switchAccount ? "Войдите под другим аккаунтом." : "Вы вышли из аккаунта. Включён локальный режим.";
    authTab = "signin";

    // Switch back to isolated guest local store (zero data leak from signed-out account!)
    const guestSaved = loadOwnerData("guest");
    state = guestSaved
      ? { ...state, ...guestSaved }
      : {
          ...state,
          watched: defaultState.watched,
          liked: defaultState.liked,
          favorites: defaultState.favorites,
          recent: [],
          wishlist: defaultState.wishlist,
          userRatings: {},
          progressMap: {},
          movieTimestamps: {},
          wishlistTimestamps: {},
          deletedMovies: {},
          deletedWishlist: {},
          pendingSync: false
        };
    render();
  }

  function isLightUiActive() {
    const bg = BACKGROUNDS.find((x) => x.id === (state.background || "default"));
    if (bg && bg.isLight !== null) return bg.isLight;
    const th = THEMES.find((x) => x.id === state.theme);
    return Boolean(th?.isLight);
  }

  let systemPerfTier = "high";

  function computeSystemPerfTier(battery) {
    try {
      if (window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
        return "eco";
      }
      if (battery && !battery.charging && typeof battery.level === "number" && battery.level <= 0.25) {
        return "eco";
      }
      const cores = Number(navigator.hardwareConcurrency || 8);
      if (cores > 0 && cores <= 4) return "balanced";
    } catch {
      // ignore
    }
    return "high";
  }

  function resolvePerfTier() {
    const p = (state.perfProfile || "AUTO").toUpperCase();
    if (p === "ECO") return "eco";
    if (p === "BALANCED") return "balanced";
    if (p === "ULTRA") return "high";
    if (state.activeTab === "player") return "eco";
    return systemPerfTier;
  }

  function initBatteryPerfWatcher() {
    systemPerfTier = computeSystemPerfTier(null);
    if (typeof navigator.getBattery === "function") {
      navigator.getBattery().then((battery) => {
        const refresh = () => {
          const next = computeSystemPerfTier(battery);
          if (next !== systemPerfTier) {
            systemPerfTier = next;
            applyTheme();
          }
        };
        refresh();
        battery.addEventListener("chargingchange", refresh);
        battery.addEventListener("levelchange", refresh);
      }).catch(() => {});
    }
  }

  let posterPrefetchObserver = null;
  function setupPosterPrefetchObserver() {
    try {
      if (posterPrefetchObserver) {
        posterPrefetchObserver.disconnect();
        posterPrefetchObserver = null;
      }
      if (typeof IntersectionObserver !== "function") return;
      const tier = resolvePerfTier();
      const margin = tier === "eco" ? "160px 0px" : "420px 0px";
      posterPrefetchObserver = new IntersectionObserver((entries, obs) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue;
          const img = entry.target;
          obs.unobserve(img);
          if (img && img.tagName === "IMG" && typeof img.decode === "function") {
            img.decode().catch(() => {});
          }
        }
      }, { root: document.getElementById("mainStage"), rootMargin: margin });

      document.querySelectorAll(".movie-card img, .editorial-shelf-card img, .editorial-continue-card img").forEach((img) => {
        posterPrefetchObserver.observe(img);
      });
    } catch {
      // ignore
    }
  }

  function applyTheme() {
    document.documentElement.setAttribute("data-theme", state.theme || "mauve");
    document.documentElement.setAttribute("data-accent", state.accent || "mauve");
    document.documentElement.setAttribute("data-bg", state.background || "default");
    document.documentElement.setAttribute("data-light-ui", isLightUiActive() ? "true" : "false");
    document.documentElement.setAttribute("data-winter", state.winterMode ? "true" : "false");
    document.documentElement.setAttribute("data-in-player", state.activeTab === "player" ? "true" : "false");
    document.documentElement.setAttribute("data-perf", resolvePerfTier());
    syncWinterSnowLoop();
  }

  // Adaptive procedural snowfall everywhere EXCEPT inside the player and ECO mode (#91)
  const snowFlakes = Array.from({ length: 64 }, (_, idx) => {
    const depth = idx < 28 ? 0 : idx < 52 ? 1 : 2;
    return {
      x: Math.random(),
      y: Math.random(),
      r: depth === 0 ? 1.1 + Math.random() * 0.9 : depth === 1 ? 2.0 + Math.random() * 1.2 : 3.1 + Math.random() * 1.6,
      vy: depth === 0 ? 0.00024 + Math.random() * 0.00018 : depth === 1 ? 0.00042 + Math.random() * 0.00025 : 0.00062 + Math.random() * 0.00032,
      swayAmp: depth === 0 ? 8 : depth === 1 ? 16 : 24,
      swayFreq: 0.45 + Math.random() * 0.75,
      phase: Math.random() * Math.PI * 2,
      alpha: depth === 0 ? 0.25 + Math.random() * 0.16 : depth === 1 ? 0.42 + Math.random() * 0.22 : 0.62 + Math.random() * 0.24
    };
  });
  let snowRafId = null;
  let snowLastTs = 0;

  function syncWinterSnowLoop() {
    const canvas = document.getElementById("winterSnowCanvas");
    if (!canvas) return;
    const tier = resolvePerfTier();
    const shouldRun = Boolean(state.winterMode && state.activeTab !== "player" && !document.hidden && tier !== "eco");
    if (!shouldRun) {
      if (snowRafId) {
        cancelAnimationFrame(snowRafId);
        snowRafId = null;
      }
      const ctx = canvas.getContext("2d");
      if (ctx) ctx.clearRect(0, 0, canvas.width, canvas.height);
      return;
    }
    if (snowRafId) return;

    const tick = (ts) => {
      const curTier = resolvePerfTier();
      if (!state.winterMode || state.activeTab === "player" || document.hidden || curTier === "eco") {
        snowRafId = null;
        return;
      }
      const isBalanced = curTier === "balanced";
      if (isBalanced && snowLastTs && ts - snowLastTs < 32) {
        snowRafId = requestAnimationFrame(tick);
        return;
      }
      const dt = snowLastTs ? Math.min(48, ts - snowLastTs) : 16;
      snowLastTs = ts;
      const dpr = isBalanced ? 1 : (window.devicePixelRatio || 1);
      const w = window.innerWidth;
      const h = window.innerHeight;
      if (canvas.width !== Math.floor(w * dpr) || canvas.height !== Math.floor(h * dpr)) {
        canvas.width = Math.floor(w * dpr);
        canvas.height = Math.floor(h * dpr);
      }
      const ctx = canvas.getContext("2d");
      if (ctx) {
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        ctx.clearRect(0, 0, w, h);
        const rgb = isLightUiActive() ? "139, 111, 127" : "247, 239, 243";
        const tSec = ts / 1000;
        const step = isBalanced ? 2 : 1;
        for (let i = 0; i < snowFlakes.length; i += step) {
          const f = snowFlakes[i];
          f.y = (f.y + f.vy * (dt / 16)) % 1.06;
          const drawY = (f.y - 0.03) * h;
          const drawX = (f.x * w + Math.sin(tSec * f.swayFreq + f.phase) * f.swayAmp + w) % w;
          ctx.beginPath();
          ctx.arc(drawX, drawY, f.r, 0, Math.PI * 2);
          ctx.fillStyle = `rgba(${rgb}, ${f.alpha.toFixed(2)})`;
          ctx.fill();
        }
      }
      snowRafId = requestAnimationFrame(tick);
    };
    snowLastTs = 0;
    snowRafId = requestAnimationFrame(tick);
  }

  function esc(str) {
    return String(str || "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  }

  function pickPreferredStream(streams) {
    if (!streams.length) return null;
    const sourceMode = state.sourceMode || "auto";
    if (sourceMode === "manual" && state.manualSourceType) {
      const manualMatch = streams.find((s) => s.type === state.manualSourceType);
      if (manualMatch) return manualMatch;
    }

    const presetObj = AUDIO_PRESETS.find((p) => p.id === (state.defaultAudioPreset || "AUTO"));
    const customKw = String(state.defaultCustomVoiceover || "").trim().toLowerCase();
    const audioKeywords = [
      ...(customKw ? [customKw] : []),
      ...(presetObj?.keywords || [])
    ];
    const qualityObj = QUALITIES.find((q) => q.id === (state.defaultQuality || "AUTO"));
    const qualityHints = qualityObj?.hints || [];

    // Always prefer verified healthy streams in Auto mode!
    const healthyPool = streams.filter((s) => s.healthy);
    const pool = healthyPool.length ? healthyPool : streams;
    if (!audioKeywords.length && !qualityHints.length) return pool[0];

    let best = pool[0];
    let bestScore = -1;
    pool.forEach((s, idx) => {
      const text = `${s.translation || ""} ${s.label || ""} ${s.quality || ""}`.toLowerCase();
      let score = (s.healthy ? 120 : 0) + (s.mode === "video" ? 30 : 0) - idx * 2;
      if (audioKeywords.some((kw) => kw && text.includes(kw))) score += 60;
      if (qualityHints.some((qh) => qh && text.includes(qh))) score += 25;
      if (score > bestScore) {
        bestScore = score;
        best = s;
      }
    });
    return best;
  }

  async function loadStreamsForMovie(movie, forceReload = false) {
    if (!movie) return;
    if (!forceReload) activeOfflinePlaybackItem = null;
    if (!forceReload && currentStreamsKpId === movie.kpId && playerStreams.length) return;
    currentStreamsKpId = movie.kpId;
    playerStreamsLoading = true;
    playerStreamError = "";
    playerStreams = [];
    activeStreamId = null;
    if (state.activeTab === "player") render();

    try {
      const refreshParam = forceReload ? "&refresh=1" : "";
      const r = await fetch(`/api/streams?kpId=${encodeURIComponent(movie.kpId)}${refreshParam}`);
      const data = await r.json();
      if (currentStreamsKpId !== movie.kpId) return;
      playerStreams = Array.isArray(data.streams) ? data.streams : [];
      if (playerStreams.length > 0) {
        const preferred = pickPreferredStream(playerStreams);
        activeStreamId = preferred?.id || playerStreams[0].id;
      } else {
        playerStreamError = "Потоки для этого фильма временно не найдены";
      }
    } catch {
      if (currentStreamsKpId !== movie.kpId) return;
      playerStreamError = "Не удалось загрузить источники видео";
    } finally {
      if (currentStreamsKpId === movie.kpId) {
        playerStreamsLoading = false;
        if (state.activeTab === "player") render();
      }
    }
  }

  async function loadDetailsForMovie(movie) {
    if (!movie) return;
    if (movieDetailsCache[movie.kpId]) return;
    if (CURATED_CAST[movie.kpId] && movie.synopsis && !movie.synopsis.startsWith("Найдено в каталоге")) {
      movieDetailsCache[movie.kpId] = { cast: CURATED_CAST[movie.kpId], synopsis: movie.synopsis };
      return;
    }
    movieDetailsLoadingKpId = movie.kpId;
    if (state.activeTab === "detail") render();
    try {
      const q = new URLSearchParams({
        kpId: movie.kpId,
        title: movie.title || "",
        year: movie.year ? String(movie.year) : ""
      });
      const r = await fetch(`/api/movie-details?${q.toString()}`);
      const data = await r.json();
      movieDetailsCache[movie.kpId] = {
        cast: (data.cast && data.cast.length ? data.cast : CURATED_CAST[movie.kpId]) || [],
        synopsis: data.synopsis || movie.synopsis || ""
      };
    } catch {
      movieDetailsCache[movie.kpId] = {
        cast: CURATED_CAST[movie.kpId] || [],
        synopsis: movie.synopsis || ""
      };
    } finally {
      if (movieDetailsLoadingKpId === movie.kpId) {
        movieDetailsLoadingKpId = null;
        if (state.activeTab === "detail") render();
      }
    }
  }

  function openMovieDetail(movie) {
    if (!movie) return;
    if (state.activeTab !== "detail" && state.activeTab !== "player") {
      state.previousTab = state.activeTab;
    }
    if (state.activeTab === "player" && state.activePlayerMovie) {
      state.miniPlayerVisible = true;
    }
    state.detailMovie = movie;
    state.activeTab = "detail";
    render();
    loadDetailsForMovie(movie);
  }

  function openMovie(movie) {
    state.activePlayerMovie = movie;
    state.miniPlayerVisible = false;
    state.activeTab = "player";
    if (!isIncognitoMode) {
      state.recent = [movie, ...state.recent.filter((m) => m.kpId !== movie.kpId)].slice(0, 12);
      markMovieMutated(movie.kpId);
      saveState();
      broadcastLocalHandoff(movie);
    }
    render();
    loadStreamsForMovie(movie);
  }

  function minimizePlayer() {
    if (state.activePlayerMovie) {
      parkLivePlayerIframe();
      state.miniPlayerVisible = true;
    }
    state.activeTab = "catalog";
    render();
  }

  function toggleInList(listName, movie) {
    if (!movie) return;
    localMutationRev++;
    const exists = state[listName].some((m) => m.kpId === movie.kpId);
    state[listName] = exists
      ? state[listName].filter((m) => m.kpId !== movie.kpId)
      : [movie, ...state[listName]];
    markMovieMutated(movie.kpId);
    // Keep wishlist.completed in sync when toggling watched status (H059)
    if (listName === "watched") {
      const nowWatched = !exists;
      state.wishlist = state.wishlist.map((w) => {
        if (w.movie?.kpId === movie.kpId && w.completed !== nowWatched) {
          markWishlistMutated(w.id, false);
          return { ...w, completed: nowWatched };
        }
        return w;
      });
    }
    saveState();
    render();
    scheduleLiveRecommendationsRefresh(false);
  }

  function toggleWishlistItemDone(id) {
    const item = state.wishlist.find((w) => w.id === id);
    if (!item) return;
    const next = !item.completed;
    state.wishlist = state.wishlist.map((w) => w.id === id ? { ...w, completed: next } : w);
    markWishlistMutated(id, false);
    if (item.movie) {
      if (next && !state.watched.some((m) => m.kpId === item.movie.kpId)) {
        state.watched = [item.movie, ...state.watched];
      } else if (!next) {
        state.watched = state.watched.filter((m) => m.kpId !== item.movie.kpId);
      }
      markMovieMutated(item.movie.kpId);
    }
    saveState();
    render();
  }

  function toggleMovieInWishlist(movie) {
    if (!movie) return;
    const existing = state.wishlist.find((w) => w.movie?.kpId === movie.kpId || w.rawTitle.toLowerCase() === movie.title.toLowerCase());
    if (existing) {
      state.wishlist = state.wishlist.filter((w) => w.id !== existing.id);
      markWishlistMutated(existing.id, true);
    } else {
      const newId = "wl_" + movie.kpId;
      state.wishlist = [{
        id: newId,
        rawTitle: movie.title,
        completed: state.watched.some((m) => m.kpId === movie.kpId),
        searching: false,
        movie
      }, ...state.wishlist];
      markWishlistMutated(newId, false);
    }
    saveState();
    render();
  }

  function getRecommendationSeeds() {
    const ratings = state.userRatings || {};
    const highRated = Object.entries(ratings)
      .filter(([, s]) => s >= 8)
      .map(([id]) => findMovieAny(id))
      .filter(Boolean);
    const likedOrFav = state.liked.length ? state.liked : state.favorites;
    const baseSeeds = state.basis === "LIKED"
      ? (likedOrFav.length ? likedOrFav : state.watched)
      : (state.watched.length ? state.watched : likedOrFav);
    const seen = new Set();
    const out = [];
    for (const m of [...highRated, ...baseSeeds]) {
      if (!m || !m.kpId || seen.has(m.kpId)) continue;
      seen.add(m.kpId);
      out.push(m);
    }
    return out;
  }

  function hasAnyRecommendationSignals() {
    return (
      state.watched.length > 0 ||
      state.liked.length > 0 ||
      state.favorites.length > 0 ||
      Object.values(state.userRatings || {}).some((v) => v >= 8)
    );
  }

  function scheduleLiveRecommendationsRefresh(forceRotate = false) {
    const seeds = getRecommendationSeeds();
    if (!seeds.length) {
      liveRecCandidates = [];
      liveRecReasons = {};
      liveRecLoading = false;
      lastLiveRecSig = "";
      return;
    }
    const nextSalt = forceRotate ? liveRecRefreshSalt + 1 : liveRecRefreshSalt;
    const sig = `${state.basis}|${seeds.slice(0, 5).map((s) => s.kpId).join(",")}|${nextSalt}`;
    if (!forceRotate && sig === lastLiveRecSig && liveRecCandidates.length) return;
    lastLiveRecSig = sig;
    liveRecRefreshSalt = nextSalt;

    clearTimeout(liveRecTimer);
    liveRecTimer = setTimeout(async () => {
      if (isFullscreenActive()) return;
      liveRecLoading = true;
      if (state.activeTab === "catalog") render();
      try {
        const excludeIds = [
          ...state.watched.map((m) => m.kpId),
          ...state.liked.map((m) => m.kpId),
          ...state.favorites.map((m) => m.kpId),
          ...Object.entries(state.userRatings || {}).filter(([, v]) => v >= 1 && v <= 4).map(([k]) => k)
        ];
        const r = await fetch("/api/recommendations/live", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            seeds: seeds.slice(0, 5).map((m) => ({
              kpId: m.kpId,
              title: m.title,
              genres: m.genres || [],
              mediaType: m.mediaType || "FILM"
            })),
            excludeIds,
            refreshSalt: nextSalt
          })
        });
        if (r.ok) {
          const d = await r.json();
          if (Array.isArray(d.candidates) && d.candidates.length) {
            liveRecCandidates = d.candidates;
          }
          if (d.reasonHints && typeof d.reasonHints === "object") {
            liveRecReasons = { ...liveRecReasons, ...d.reasonHints };
          }
        }
      } catch {
        // offline fallback uses curated pool
      } finally {
        liveRecLoading = false;
        if (state.activeTab === "catalog" && !isFullscreenActive()) render();
        if (activeModal === "settings") renderModal();
      }
    }, forceRotate ? 10 : 320);
  }

  function computeRecommendations() {
    const watchedIds = new Set(state.watched.map((m) => m.kpId));
    const ratings = state.userRatings || {};
    const lowRated = Object.entries(ratings)
      .filter(([, s]) => s >= 1 && s <= 4)
      .map(([id]) => findMovieAny(id))
      .filter(Boolean);
    const lowRatedIds = new Set(lowRated.map((m) => m.kpId));

    const seeds = getRecommendationSeeds();
    if (!seeds.length) {
      return [];
    }
    const seedIds = new Set(seeds.map((m) => m.kpId));

    const poolMap = new Map();
    CURATED.forEach((m) => poolMap.set(m.kpId, m));
    liveRecCandidates.forEach((m) => {
      if (m && m.kpId && !poolMap.has(m.kpId)) poolMap.set(m.kpId, m);
    });
    const liveIds = new Set(liveRecCandidates.map((m) => m.kpId));

    const generic = new Set(["фильм", "сериал", "кино"]);
    const genreScores = {};
    seeds.forEach((m) => {
      const boost = (ratings[m.kpId] >= 9 ? 2.0 : ratings[m.kpId] === 8 ? 1.5 : 1.0);
      (m.genres || []).forEach((g) => {
        if (!generic.has(String(g).toLowerCase())) {
          genreScores[g] = (genreScores[g] || 0) + boost;
        }
      });
    });
    const dislikedGenres = new Set();
    lowRated.forEach((m) => (m.genres || []).forEach((g) => dislikedGenres.add(g)));

    const scored = [...poolMap.values()]
      .filter((m) => !watchedIds.has(m.kpId) && !seedIds.has(m.kpId) && !lowRatedIds.has(m.kpId))
      .map((m) => {
        const effCount = Math.max(1, (m.genres || []).filter((g) => !generic.has(String(g).toLowerCase())).length);
        const pos = (m.genres || []).reduce((acc, g) => acc + (genreScores[g] || 0), 0) / Math.sqrt(effCount);
        const penalty = (m.genres || []).reduce((acc, g) => acc + (dislikedGenres.has(g) ? (genreScores[g] ? 1.0 : 2.5) : 0), 0);
        const overlap = pos - penalty;
        const hint = liveRecReasons[m.kpId] || "";
        const qScale = m.ratingKp >= 7.4 ? 1.0 : m.ratingKp >= 6.8 ? 0.8 : m.ratingKp === 0 ? 0.5 : 0.25;
        const liveBoost = liveIds.has(m.kpId)
          ? ((/режиссёр|серии|вселенн|стиль/i.test(hint) ? 14 : 9) * qScale)
          : 0;
        const ratingPart = m.ratingKp >= 6.5 ? Math.min(18, (m.ratingKp - 6.5) * 6.5) : m.ratingKp > 0 ? -8 : 2;
        const jitter = liveRecRefreshSalt > 0
          ? (Math.abs((Number(m.kpId) || 7) * 31 ^ (liveRecRefreshSalt * 7919)) % 15) - 5
          : 0;
        const sortScore = overlap * 3.2 + liveBoost + ratingPart + jitter;
        const match = Math.min(98, Math.max(73, Math.round(70 + sortScore * 0.72)));
        const primarySeed = seeds[0];
        const reason = hint || (primarySeed
          ? `Похоже на «${primarySeed.title}» · ${(m.genres || []).slice(0, 2).join(", ") || m.mediaType}`
          : `Высокий рейтинг ${m.ratingKp ? m.ratingKp.toFixed(1) : ""}`);
        return { movie: m, match, sortScore, reason };
      })
      .sort((a, b) => b.sortScore - a.sortScore);

    // MMR-style diversity re-ranking
    const picked = [];
    const genreCounts = {};
    const stems = new Set();
    const pool = [...scored];
    while (picked.length < 12 && pool.length) {
      let bestIdx = 0;
      let bestVal = -Infinity;
      for (let i = 0; i < pool.length; i++) {
        const item = pool[i];
        const pg = ((item.movie.genres || []).find((g) => !generic.has(String(g).toLowerCase())) || "").toLowerCase();
        const stem = String(item.movie.title || "").toLowerCase().split(/[:\s]/)[0].slice(0, 8);
        let adj = item.sortScore;
        if (pg && (genreCounts[pg] || 0) >= 2) adj -= ((genreCounts[pg] || 0) - 1) * 5.5;
        if (stem.length >= 4 && stems.has(stem)) adj -= 10;
        if (adj > bestVal) {
          bestVal = adj;
          bestIdx = i;
        }
      }
      const chosen = pool.splice(bestIdx, 1)[0];
      const pg = ((chosen.movie.genres || []).find((g) => !generic.has(String(g).toLowerCase())) || "").toLowerCase();
      const stem = String(chosen.movie.title || "").toLowerCase().split(/[:\s]/)[0].slice(0, 8);
      if (pg) genreCounts[pg] = (genreCounts[pg] || 0) + 1;
      if (stem.length >= 4) stems.add(stem);
      picked.push(chosen);
    }
    return picked;
  }

  const EN_TO_RU_LAYOUT = {
    q: "й", w: "ц", e: "у", r: "к", t: "е", y: "н", u: "г", i: "ш", o: "щ", p: "з", "[": "х", "]": "ъ",
    a: "ф", s: "ы", d: "в", f: "а", g: "п", h: "р", j: "о", k: "л", l: "д", ";": "ж", "'": "э",
    z: "я", x: "ч", c: "с", v: "м", b: "и", n: "т", m: "ь", ",": "б", ".": "ю", "`": "ё"
  };
  const RU_TO_EN_LAYOUT = Object.fromEntries(Object.entries(EN_TO_RU_LAYOUT).map(([k, v]) => [v, k]));

  function swapKeyboardLayout(str) {
    const low = String(str || "").toLowerCase();
    const map = /[а-яё]/.test(low) ? RU_TO_EN_LAYOUT : EN_TO_RU_LAYOUT;
    return low.split("").map((c) => map[c] || c).join("");
  }

  function parseInlineSearch(raw) {
    const f = { yearMin: null, yearMax: null, minRating: null, genre: null, country: null, mediaType: null };
    const free = String(raw || "").replace(/(?:^|\s)(год|year|рейтинг|rating|жанр|genre|страна|country|тип|type):([^\s]+)/gi, (_, k, v) => {
      const key = k.toLowerCase();
      const val = v.trim();
      if (key === "год" || key === "year") {
        const rng = val.match(/^(\d{4})[-–](\d{4})$/);
        if (rng) { f.yearMin = Number(rng[1]); f.yearMax = Number(rng[2]); }
        else if (val.endsWith("+")) { f.yearMin = Number(val.slice(0, -1)) || null; }
        else if (/^\d{4}$/.test(val)) { f.yearMin = Number(val); f.yearMax = Number(val); }
      } else if (key === "рейтинг" || key === "rating") {
        const n = parseFloat(val.replace("+", "").replace(",", "."));
        if (Number.isFinite(n) && n > 0 && n <= 10) f.minRating = n;
      } else if (key === "жанр" || key === "genre") {
        f.genre = val.replace(/_/g, " ").toLowerCase();
      } else if (key === "страна" || key === "country") {
        f.country = val.replace(/_/g, " ").toLowerCase();
      } else if (key === "тип" || key === "type") {
        const vl = val.toLowerCase();
        if (vl.startsWith("сер") || vl.startsWith("ser") || vl === "tv") f.mediaType = "SERIES";
        else if (vl.startsWith("фил") || vl.startsWith("fil") || vl === "movie") f.mediaType = "FILM";
      }
      return "";
    }).replace(/\s+/g, " ").trim();
    const swapped = swapKeyboardLayout(free);
    const hasFilters = Boolean(f.yearMin || f.yearMax || f.minRating || f.genre || f.country || f.mediaType);
    return { free: free.toLowerCase(), swapped: swapped === free.toLowerCase() ? "" : swapped, filters: f, hasFilters };
  }

  function movieMatchesInlineFilters(m, f) {
    if (f.yearMin && (!m.year || m.year < f.yearMin)) return false;
    if (f.yearMax && (!m.year || m.year > f.yearMax)) return false;
    if (f.minRating && Number(m.ratingKp || 0) < f.minRating) return false;
    if (f.mediaType && m.mediaType !== f.mediaType) return false;
    if (f.genre) {
      const gs = swapKeyboardLayout(f.genre);
      if (!(m.genres || []).some((g) => g.toLowerCase().includes(f.genre) || g.toLowerCase().includes(gs))) return false;
    }
    if (f.country) {
      const cs = swapKeyboardLayout(f.country);
      const mc = (m.country || "").toLowerCase();
      if (!mc.includes(f.country) && !mc.includes(cs)) return false;
    }
    return true;
  }

  function movieMatchesSmartText(m, q, swapped) {
    if (!q) return true;
    if (String(m.kpId) === q) return true;
    const t = (m.title || "").toLowerCase();
    const o = (m.originalTitle || "").toLowerCase();
    const genres = (m.genres || []).join(" ").toLowerCase();
    const cast = (CURATED_CAST[m.kpId] || []).map((c) => `${c.name} ${c.role || ""}`).join(" ").toLowerCase();
    const hay = `${t} ${o} ${genres} ${cast}`;
    if (hay.includes(q) || (swapped && hay.includes(swapped))) return true;
    return false;
  }

  function getFilteredCatalog() {
    const raw = state.searchQuery.trim();
    if (raw) {
      const parsed = parseInlineSearch(raw);
      const merged = new Map();
      onlineResults
        .filter((m) => movieMatchesInlineFilters(m, parsed.filters))
        .forEach((m) => merged.set(m.kpId, m));
      CURATED.filter((m) =>
        movieMatchesInlineFilters(m, parsed.filters) &&
        movieMatchesSmartText(m, parsed.free, parsed.swapped)
      ).forEach((m) => { if (!merged.has(m.kpId)) merged.set(m.kpId, m); });
      return [...merged.values()];
    }
    return CURATED.filter((m) => {
      switch (state.filter) {
        case "Топ 250": return m.isTop250;
        case "Фильмы": return m.mediaType === "FILM";
        case "Сериалы": return m.mediaType === "SERIES";
        case "Все": return true;
        default: return (m.genres || []).some((g) => g.toLowerCase().includes(state.filter.toLowerCase()));
      }
    });
  }

  function parseTitlesFromRaw(raw) {
    const noise = new Set(["назад", "поиск", "отмена", "готово", "заметки", "список", "фильмы", "сериалы", "notes", "search", "done"]);
    const seen = new Set();
    const out = [];
    for (const line of String(raw || "").split(/\r?\n/)) {
      const trimmed = line.trim();
      if (!trimmed || /^\[Note:/i.test(trimmed)) continue;
      if (/^\d{1,2}:\d{2}/.test(trimmed) || /^\d{1,3}%$/.test(trimmed)) continue;
      const cleaned = trimmed
        .replace(/^\s*(?:\[[ xX✓✔]?]|☐|☑|✅|✔|✓|•|—|–|-|\*|#?\d{1,3}[.)\-:])\s*/g, "")
        .replace(/\s+/g, " ")
        .trim();
      if (cleaned.length < 2 || cleaned.length > 90 || !/[а-яёa-z]/i.test(cleaned)) continue;
      const key = cleaned.toLowerCase();
      if (noise.has(key) || seen.has(key)) continue;
      seen.add(key);
      out.push(cleaned);
    }
    return out;
  }

  async function resolveWishlistItem(item) {
    const ownerAtStart = activeOwnerKey();
    const local = CURATED.find((m) => m.title.toLowerCase() === item.rawTitle.toLowerCase());
    let match = local || null;
    if (!match) {
      try {
        const r = await fetch(`/api/search?q=${encodeURIComponent(item.rawTitle)}`);
        const d = await r.json();
        match = d.items?.[0] || null;
      } catch {
        match = null;
      }
    }
    // Guard against account switch or item deletion while async search was in flight (H060)
    if (activeOwnerKey() !== ownerAtStart) return;
    if (!state.wishlist.some((w) => w.id === item.id)) return;
    localMutationRev++;
    state.wishlist = state.wishlist.map((w) => {
      if (w.id !== item.id) return w;
      const isWatched = match ? state.watched.some((m) => m.kpId === match.kpId) : w.completed;
      return { ...w, searching: false, movie: match, completed: Boolean(w.completed || isWatched) };
    });
    markWishlistMutated(item.id, false);
    saveState();
    render();
  }

  async function importRawText(raw) {
    const titles = parseTitlesFromRaw(raw);
    if (!titles.length) return;
    const existing = new Set(state.wishlist.map((w) => w.rawTitle.toLowerCase()));
    const created = [];
    for (const title of titles) {
      if (existing.has(title.toLowerCase())) continue;
      existing.add(title.toLowerCase());
      const local = CURATED.find((m) => m.title.toLowerCase() === title.toLowerCase()) || null;
      created.push({
        id: "wl_" + Math.random().toString(36).slice(2, 9),
        rawTitle: title,
        completed: local ? state.watched.some((m) => m.kpId === local.kpId) : false,
        searching: !local,
        movie: local
      });
    }
    if (!created.length) return;
    state.wishlist = [...created, ...state.wishlist];
    created.forEach((c) => markWishlistMutated(c.id, false));
    importDraft = "";
    ocrError = "";
    activeModal = null;
    saveState();
    render();

    for (const item of created.filter((x) => x.searching)) {
      await resolveWishlistItem(item);
    }
  }

  function prepareImageDataUrlForOcr(file) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onerror = reject;
      reader.onload = () => {
        const img = new Image();
        img.onerror = () => resolve(reader.result);
        img.onload = () => {
          const maxSide = 1500;
          const scale = Math.min(1, maxSide / Math.max(img.width, img.height));
          const w = Math.max(1, Math.round(img.width * scale));
          const h = Math.max(1, Math.round(img.height * scale));
          const canvas = document.createElement("canvas");
          canvas.width = w;
          canvas.height = h;
          const ctx = canvas.getContext("2d");
          ctx.drawImage(img, 0, 0, w, h);
          const imgData = ctx.getImageData(0, 0, w, h);
          const data = imgData.data;
          let sum = 0;
          let count = 0;
          for (let i = 0; i < data.length; i += 64) {
            sum += 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2];
            count++;
          }
          const isDark = count > 0 && (sum / count) < 115;
          for (let i = 0; i < data.length; i += 4) {
            let lum = 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2];
            if (isDark) lum = 255 - lum;
            lum = Math.max(0, Math.min(255, (lum - 128) * 1.35 + 128));
            data[i] = data[i + 1] = data[i + 2] = lum;
          }
          ctx.putImageData(imgData, 0, 0);
          resolve(canvas.toDataURL("image/jpeg", 0.88));
        };
        img.src = reader.result;
      };
      reader.readAsDataURL(file);
    });
  }

  async function processScreenshotFile(file) {
    if (!file) return;
    ocrLoading = true;
    ocrError = "";
    activeModal = "import";
    renderModal();
    try {
      const prepared = await prepareImageDataUrlForOcr(file);
      const r = await fetch("/api/ocr", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ imageDataUrl: prepared })
      });
      const d = await r.json();
      if (!r.ok || !d.text) {
        ocrError = d.error || "Не удалось распознать названия на скриншоте";
      } else {
        importDraft = importDraft ? `${importDraft}\n${d.text}` : d.text;
      }
    } catch {
      ocrError = "Ошибка распознавания скриншота";
    } finally {
      ocrLoading = false;
      renderModal();
    }
  }

  async function runAiAdvisor(customPrompt) {
    const q = (customPrompt || aiPrompt).trim();
    if (!q) return;
    aiPrompt = q;
    aiLoading = true;
    renderModal();

    try {
      if (state.aiModel === "GEMINI" && state.geminiApiKey.trim()) {
        const r = await fetch("/api/ai/gemini", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ prompt: q, apiKey: state.geminiApiKey.trim() })
        });
        if (r.ok) {
          aiResult = await r.json();
          aiLoading = false;
          renderModal();
          return;
        }
      }

      const low = q.toLowerCase();
      const keywords = [
        { k: ["космос", "фантаст", "нолан", "врем", "sci-fi"], g: "Фантастика", label: "космос и фантастика" },
        { k: ["триллер", "детектив", "запут", "мрачн", "неожид"], g: "Триллер", label: "напряжённый триллер" },
        { k: ["драм", "смысл", "жизн", "трог"], g: "Драма", label: "сильная драма" },
        { k: ["комед", "лёгк", "легк", "уют", "весел"], g: "Комедия", label: "лёгкая комедия" },
        { k: ["аниме", "миядзак", "япон"], g: "Аниме", label: "аниме" },
        { k: ["сериал", "выходн", "сезон"], g: "SERIES", label: "сериалы" }
      ];
      const matched = keywords.filter((x) => x.k.some((w) => low.includes(w)));
      const scored = CURATED.map((m) => {
        let s = m.ratingKp * 4;
        for (const kw of matched) {
          if (kw.g === "SERIES" && m.mediaType === "SERIES") s += 35;
          else if ((m.genres || []).some((g) => g.toLowerCase().includes(kw.g.toLowerCase()))) s += 30;
        }
        return {
          movie: m,
          matchPercent: Math.min(98, Math.max(78, Math.round(52 + s * 0.6))),
          reason: (m.genres || []).slice(0, 2).join(" · ")
        };
      }).sort((a, b) => b.matchPercent - a.matchPercent).slice(0, 4);

      const live = await fetch(`/api/search?q=${encodeURIComponent(q)}`).then((r) => r.json()).catch(() => ({ items: [] }));
      const liveFirst = live.items?.[0];
      const recs = [...scored];
      if (liveFirst && !recs.some((r) => r.movie.kpId === liveFirst.kpId)) {
        recs.unshift({ movie: liveFirst, matchPercent: 95, reason: "Прямое совпадение в каталоге" });
      }
      aiResult = {
        summary: matched.length
          ? `Подобрал фильмы по запросу: ${matched.map((x) => x.label).join(", ")}.`
          : "Подобрал подходящие фильмы с высоким рейтингом.",
        recommendations: recs.slice(0, 5),
        usedModelLabel: "KinoAI"
      };
    } finally {
      aiLoading = false;
      renderModal();
    }
  }

  function renderMovieCardHtml(movie, extraSub) {
    const sub = extraSub || [movie.ratingKp ? movie.ratingKp.toFixed(1) : "", movie.year || "", movie.genres?.[0] || ""].filter(Boolean).join(" · ");
    return `
      <div class="movie-card" data-play-id="${esc(movie.kpId)}">
        <div class="poster-wrap">
          <img src="${esc(movie.posterUrl)}" alt="${esc(movie.title)}" loading="lazy" decoding="async" onerror="this.style.display='none';this.nextElementSibling.style.display='flex';" />
          <div class="poster-fallback" style="display:none;">${esc(movie.title)}</div>
        </div>
        <div class="movie-card-meta">
          <div class="movie-card-title">${esc(movie.title)}</div>
          <div class="movie-card-sub">${esc(sub)}</div>
        </div>
      </div>
    `;
  }

  /**
   * Builds a Telegram iOS-style swipeable list row HTML:
   * - Swipe right -> leading quick action (e.g., Просмотрено / Лайк)
   * - Swipe left -> multi-action drawer (Смотреть / Лайк / Удалить) with deep-swipe delete
   */
  function renderSwipeRowHtml({ rowKey, leftAction, rightActions, foregroundHtml }) {
    const rightWidth = rightActions.length * 76;
    return `
      <div class="swipe-row-shell" data-swipe-key="${esc(rowKey)}" data-right-width="${rightWidth}">
        ${leftAction ? `
          <div class="swipe-bg-left">
            <button class="swipe-action-btn ${esc(leftAction.tone || "tone-primary")}" style="width:100%;" data-swipe-act="${esc(leftAction.action)}" data-swipe-id="${esc(rowKey)}">
              <span class="swipe-action-icon">${leftAction.icon}</span>
              <span>${esc(leftAction.label)}</span>
            </button>
          </div>
        ` : ""}
        <div class="swipe-bg-right">
          ${rightActions.map((a) => `
            <button class="swipe-action-btn ${esc(a.tone || "tone-play")}" data-swipe-act="${esc(a.action)}" data-swipe-id="${esc(rowKey)}">
              <span class="swipe-action-icon">${a.icon}</span>
              <span>${esc(a.label)}</span>
            </button>
          `).join("")}
        </div>
        <div class="swipe-foreground">${foregroundHtml}</div>
      </div>
    `;
  }

  /**
   * Attaches Telegram iOS-style pointer drag + trackpad two-finger horizontal swipe
   * to all `.swipe-row-shell` rows inside a container.
   */
  function attachTelegramSwipeHandlers(container, onAction) {
    let openRow = null;

    function closeRow(shell) {
      if (!shell) return;
      const fg = shell.querySelector(".swipe-foreground");
      if (fg) {
        fg.classList.remove("dragging");
        fg.style.transform = "translate3d(0,0,0)";
      }
      shell.dataset.offset = "0";
      if (openRow === shell) openRow = null;
    }

    container.querySelectorAll(".swipe-row-shell").forEach((shell) => {
      const fg = shell.querySelector(".swipe-foreground");
      const hasLeft = Boolean(shell.querySelector(".swipe-bg-left"));
      const leftMax = hasLeft ? 112 : 0;
      const rightWidth = Number(shell.dataset.rightWidth || 228);
      const key = shell.dataset.swipeKey;
      shell.dataset.offset = "0";

      // Click on revealed action buttons
      shell.querySelectorAll("[data-swipe-act]").forEach((btn) => {
        btn.addEventListener("click", (e) => {
          e.stopPropagation();
          const act = btn.dataset.swipeAct;
          closeRow(shell);
          onAction(act, key);
        });
      });

      let startX = 0;
      let startY = 0;
      let baseOffset = 0;
      let isTracking = false;
      let isHorizontal = false;
      let moved = false;

      const setOffset = (val) => {
        const clamped = Math.max(-(rightWidth + 90), Math.min(leftMax + 36, val));
        shell.dataset.offset = String(clamped);
        fg.style.transform = `translate3d(${clamped}px, 0, 0)`;
      };

      const finishGesture = () => {
        fg.classList.remove("dragging");
        const cur = Number(shell.dataset.offset || 0);
        if (hasLeft && cur > 76) {
          closeRow(shell);
          const leftBtn = shell.querySelector(".swipe-bg-left [data-swipe-act]");
          if (leftBtn) onAction(leftBtn.dataset.swipeAct, key);
          return;
        }
        if (cur < -(rightWidth + 55)) {
          // Deep full swipe left triggers destructive action (last button)
          closeRow(shell);
          const rightBtns = shell.querySelectorAll(".swipe-bg-right [data-swipe-act]");
          const last = rightBtns[rightBtns.length - 1];
          if (last) onAction(last.dataset.swipeAct, key);
          return;
        }
        if (cur < -64) {
          if (openRow && openRow !== shell) closeRow(openRow);
          openRow = shell;
          shell.dataset.offset = String(-rightWidth);
          fg.style.transform = `translate3d(${-rightWidth}px, 0, 0)`;
          return;
        }
        closeRow(shell);
      };

      fg.addEventListener("pointerdown", (e) => {
        if (e.button !== 0) return;
        if (e.target.closest("button")) return;
        if (openRow && openRow !== shell) closeRow(openRow);
        startX = e.clientX;
        startY = e.clientY;
        baseOffset = Number(shell.dataset.offset || 0);
        isTracking = true;
        isHorizontal = false;
        moved = false;
      });

      fg.addEventListener("pointermove", (e) => {
        if (!isTracking) return;
        const dx = e.clientX - startX;
        const dy = e.clientY - startY;
        if (!isHorizontal) {
          if (Math.abs(dx) < 8 && Math.abs(dy) < 8) return;
          if (Math.abs(dy) > Math.abs(dx)) {
            isTracking = false;
            return;
          }
          isHorizontal = true;
          moved = true;
          fg.classList.add("dragging");
          try { fg.setPointerCapture(e.pointerId); } catch {}
        }
        setOffset(baseOffset + dx);
      });

      const endPointer = () => {
        if (!isTracking) return;
        isTracking = false;
        if (isHorizontal) finishGesture();
      };
      fg.addEventListener("pointerup", endPointer);
      fg.addEventListener("pointercancel", endPointer);

      // Block accidental row tap right after a drag or when closing an open swipe drawer
      fg.addEventListener("click", (e) => {
        if (moved) {
          e.stopPropagation();
          e.preventDefault();
          moved = false;
          return;
        }
        if (Number(shell.dataset.offset || 0) !== 0) {
          e.stopPropagation();
          e.preventDefault();
          closeRow(shell);
        }
      }, true);

      // Trackpad two-finger horizontal swipe (like macOS/Telegram Desktop)
      let wheelTimer = null;
      shell.addEventListener("wheel", (e) => {
        if (Math.abs(e.deltaX) <= Math.abs(e.deltaY) || Math.abs(e.deltaX) < 3) return;
        e.preventDefault();
        if (openRow && openRow !== shell) closeRow(openRow);
        fg.classList.add("dragging");
        const cur = Number(shell.dataset.offset || 0);
        setOffset(cur - e.deltaX);
        clearTimeout(wheelTimer);
        wheelTimer = setTimeout(finishGesture, 140);
      }, { passive: false });
    });
  }

  function findMovieAny(kpId) {
    return (
      CURATED.find((m) => m.kpId === kpId) ||
      liveRecCandidates.find((m) => m.kpId === kpId) ||
      onlineResults.find((m) => m.kpId === kpId) ||
      state.recent.find((m) => m.kpId === kpId) ||
      state.watched.find((m) => m.kpId === kpId) ||
      state.favorites.find((m) => m.kpId === kpId) ||
      state.wishlist.find((w) => w.movie?.kpId === kpId)?.movie ||
      aiResult?.recommendations?.find((r) => r.movie.kpId === kpId)?.movie ||
      null
    );
  }

  function getSpotlightMovies() {
    const recs = computeRecommendations();
    const out = [];
    const seen = new Set();
    for (const r of recs.slice(0, 2)) {
      if (r.movie && !seen.has(r.movie.kpId)) {
        seen.add(r.movie.kpId);
        out.push({ movie: r.movie, match: r.match });
      }
    }
    for (const m of CURATED.filter((x) => x.isFeatured)) {
      if (!seen.has(m.kpId) && out.length < 5) {
        seen.add(m.kpId);
        out.push({ movie: m, match: null });
      }
    }
    return out.length ? out : CURATED.slice(0, 5).map((m) => ({ movie: m, match: null }));
  }

  function renderCatalog() {
    const spotlightList = getSpotlightMovies();
    const spotEntry = spotlightList[state.spotlightIndex % spotlightList.length];
    const spot = spotEntry.movie;
    const isFav = state.favorites.some((m) => m.kpId === spot.kpId);
    const recs = computeRecommendations();
    const displayed = getFilteredCatalog();
    const isSearching = state.searchQuery.trim().length > 0;
    const showEditorial = !isSearching && state.filter === "Все";

    const top10 = [...CURATED].sort((a, b) => (b.ratingKp || 0) - (a.ratingKp || 0)).slice(0, 10);
    const seriesShelf = CURATED.filter((m) => m.mediaType === "SERIES").slice(0, 10);
    const newShelf = CURATED.filter((m) => m.isNewRelease || (m.year || 0) >= 2022).slice(0, 10);
    const starterPicks = (() => {
      const want = ["Фантастика", "Триллер", "Драма", "Аниме", "Криминал", "Комедия", "Приключения"];
      const picked = [];
      const seen = new Set();
      for (const g of want) {
        const hit = CURATED.find((m) => !seen.has(m.kpId) && (m.genres || []).some((x) => x.toLowerCase() === g.toLowerCase()));
        if (hit) { seen.add(hit.kpId); picked.push(hit); }
      }
      return picked.length ? picked : CURATED.slice(0, 7);
    })();
    const likedIds = new Set(state.liked.map((m) => m.kpId));

    return `
      <div class="top-bar">
        <div>
          <div class="page-title">Mauve</div>
          <div class="page-sub">Кинотеатр и живые рекомендации</div>
        </div>
        <div style="display:flex;align-items:center;gap:10px;">
          <div class="search-box">
            <span style="color:var(--mauve-text-muted)">⌕</span>
            <input id="catalogSearchInput" type="text" placeholder="Фильм, сериал или ID Кинопоиска" value="${esc(state.searchQuery)}" />
            ${state.searchQuery ? `<button id="clearSearchBtn" style="color:var(--mauve-text-secondary)">✕</button>` : ""}
          </div>
          <button class="btn-secondary" id="catalogAiRow" style="height:40px;white-space:nowrap;">✦ AI-подбор</button>
        </div>
      </div>

      ${showEditorial ? `
        <div class="editorial-hero">
          <div class="editorial-hero-bg" style="background-image:url('${esc(spot.posterUrl)}')"></div>
          <div class="editorial-hero-scrim"></div>
          <div class="editorial-hero-inner">
            <div class="editorial-hero-copy">
              <div class="editorial-hero-eyebrow">${spotEntry.match ? `ПОДОБРАНО ДЛЯ ВАС · ${spotEntry.match}%` : "ФИЛЬМ ВЕЧЕРА"}</div>
              <div class="editorial-hero-title">${esc(spot.title)}</div>
              <div class="editorial-hero-meta">
                ${spot.ratingKp > 0 ? `<span class="hero-rating-pill">★ ${spot.ratingKp.toFixed(1)}</span>` : ""}
                <span>${esc([spot.year, spot.duration, (spot.genres || []).slice(0, 3).join(" · ")].filter(Boolean).join(" · "))}</span>
              </div>
              <div class="editorial-hero-desc">${esc(spot.synopsis || "")}</div>
              <div class="editorial-hero-actions">
                <button class="btn-primary" id="spotWatchNowBtn">▶ Смотреть</button>
                <button class="btn-secondary" data-detail-id="${esc(spot.kpId)}">Подробнее</button>
                <button class="btn-secondary ${isFav ? "active" : ""}" id="spotFavBtn">${isFav ? "✓ В избранном" : "Сохранить"}</button>
              </div>
            </div>
            <img class="editorial-hero-poster" src="${esc(spot.posterUrl)}" alt="${esc(spot.title)}" data-detail-id="${esc(spot.kpId)}" />
          </div>
          <div class="editorial-hero-dots">
            ${spotlightList.map((_, i) => `<button class="dot ${i === state.spotlightIndex % spotlightList.length ? "active" : ""}" data-spot-idx="${i}"></button>`).join("")}
          </div>
        </div>

        <div class="section-header" style="margin-top:6px;">
          <div>
            <div class="section-title">${recs.length ? "Для вас" : "Соберите свой вкус"}</div>
            <div class="section-sub">${recs.length
              ? (liveRecLoading ? "Обновляем живую подборку…" : `Живой подбор · ${state.basis === "LIKED" ? "по лайкам" : "по просмотрам"}`)
              : "Отметьте ♥ пару любимых фильмов — сразу подберём похожее"}</div>
          </div>
          <div style="display:flex;align-items:center;gap:8px;">
            ${recs.length ? `
              <div class="segmented">
                <button class="seg-btn ${state.basis === "WATCHED" ? "active" : ""}" data-basis="WATCHED">По просмотрам</button>
                <button class="seg-btn ${state.basis === "LIKED" ? "active" : ""}" data-basis="LIKED">По лайкам</button>
              </div>
              <button class="btn-secondary" id="refreshRecsBtn" style="height:34px;padding:0 12px;" title="Обновить живую подборку">${liveRecLoading ? "…" : "↻ Обновить"}</button>
            ` : ""}
          </div>
        </div>
        ${recs.length ? `
          <div class="movie-shelf">
            ${recs.map((r) => `
              <div class="movie-card rec-card" data-play-id="${esc(r.movie.kpId)}">
                <div class="poster-wrap">
                  <img class="movie-poster" src="${esc(r.movie.posterUrl)}" alt="${esc(r.movie.title)}" loading="lazy" />
                  <span class="poster-match-badge">${r.match}%</span>
                  ${r.movie.ratingKp > 0 ? `<span class="poster-rating-badge">★ ${r.movie.ratingKp.toFixed(1)}</span>` : ""}
                </div>
                <div class="movie-info">
                  <div class="movie-title">${esc(r.movie.title)}</div>
                  <div class="rec-reason">${esc(r.reason)}</div>
                </div>
              </div>
            `).join("")}
          </div>
        ` : `
          <div class="movie-shelf">
            ${starterPicks.map((m) => `
              <div class="movie-card starter-card" data-play-id="${esc(m.kpId)}">
                <div class="poster-wrap">
                  <img class="movie-poster" src="${esc(m.posterUrl)}" alt="${esc(m.title)}" loading="lazy" />
                  ${m.ratingKp > 0 ? `<span class="poster-rating-badge">★ ${m.ratingKp.toFixed(1)}</span>` : ""}
                  <button class="starter-like-btn ${likedIds.has(m.kpId) ? "active" : ""}" data-starter-like="${esc(m.kpId)}" title="Нравится">${likedIds.has(m.kpId) ? "♥" : "♡"}</button>
                </div>
                <div class="movie-info">
                  <div class="movie-title">${esc(m.title)}</div>
                  <div class="movie-meta">${esc((m.genres || [])[0] || m.mediaType)}</div>
                </div>
              </div>
            `).join("")}
          </div>
        `}
      ` : ""}

      <div class="filter-row">
        ${FILTERS.map((f) => `<button class="filter-chip ${state.filter === f ? "active" : ""}" data-filter="${esc(f)}">${esc(f)}</button>`).join("")}
      </div>

      ${showEditorial ? `
        <div class="section-header">
          <div>
            <div class="section-title">Топ 10 по рейтингу</div>
            <div class="section-sub">Кинопоиск</div>
          </div>
        </div>
        <div class="movie-shelf">
          ${top10.map((m, idx) => `
            <div class="top10-item" data-play-id="${esc(m.kpId)}">
              <div class="top10-rank">${idx + 1}</div>
              ${renderMovieCardHtml(m)}
            </div>
          `).join("")}
        </div>

        ${seriesShelf.length ? `
          <div class="section-header">
            <div>
              <div class="section-title">Сериалы на выходные</div>
              <div class="section-sub">Высокий рейтинг</div>
            </div>
          </div>
          <div class="movie-shelf">
            ${seriesShelf.map((m) => renderMovieCardHtml(m)).join("")}
          </div>
        ` : ""}

        ${newShelf.length ? `
          <div class="section-header">
            <div>
              <div class="section-title">Новинки и хиты</div>
              <div class="section-sub">Свежее в каталоге</div>
            </div>
          </div>
          <div class="movie-shelf">
            ${newShelf.map((m) => renderMovieCardHtml(m)).join("")}
          </div>
        ` : ""}
      ` : ""}

      <div class="section-header">
        <div class="section-title">${isSearching ? `Найдено · ${displayed.length}` : (state.filter === "Все" ? "Каталог" : esc(state.filter))}</div>
        <div class="section-sub">${isSearchingOnline ? "Ищем в каталоге..." : "Встроенный плеер"}</div>
      </div>

      ${displayed.length ? `
        <div class="movie-grid">
          ${displayed.map((m) => renderMovieCardHtml(m)).join("")}
        </div>
      ` : `
        <div class="card" style="text-align:center;padding:30px;">
          <div style="font-weight:500;margin-bottom:4px;">${isSearchingOnline ? "Ищем в каталоге..." : "Ничего не найдено"}</div>
          <div class="section-sub">Введите другое название, ID фильма или ссылку</div>
        </div>
      `}
    `;
  }

  function renderWishlist() {
    const total = state.wishlist.length;
    const done = state.wishlist.filter((w) => w.completed).length;
    const pct = total ? Math.round((done / total) * 100) : 0;
    const visible = state.wishlist.filter((w) =>
      state.wishlistFilter === "PENDING" ? !w.completed :
      state.wishlistFilter === "DONE" ? w.completed : true
    );

    return `
      <div class="card" style="display:flex;flex-direction:column;gap:14px;">
        <div class="top-bar">
          <div>
            <div class="page-title">Список желаний</div>
            <div class="page-sub">${done} из ${total} просмотрено · осталось ${total - done}</div>
          </div>
          <div style="font-size:18px;font-weight:600;color:var(--mauve-accent);">${pct}%</div>
        </div>
        <div class="progress-track"><div class="progress-fill" style="width:${pct}%"></div></div>
        <div style="display:flex;gap:10px;flex-wrap:wrap;">
          <button class="btn-primary" id="wlImportTextBtn">Вставить текст</button>
          <button class="btn-secondary" id="wlImportShotBtn">Загрузить скриншот (или Ctrl+V)</button>
          <button class="btn-secondary" id="wlRouletteBtn">🎲 Рулетка</button>
        </div>
      </div>

      <div style="display:flex;gap:10px;align-items:center;">
        <div class="search-box" style="max-width:none;">
          <input id="wlQuickInput" type="text" placeholder="Добавить фильм в список и сразу найти..." />
        </div>
        <button class="btn-primary" id="wlQuickAddBtn">Найти</button>
      </div>

      <div class="section-header">
        <div class="filter-row">
          <button class="filter-chip ${state.wishlistFilter === "ALL" ? "active" : ""}" data-wl-filter="ALL">Все · ${total}</button>
          <button class="filter-chip ${state.wishlistFilter === "PENDING" ? "active" : ""}" data-wl-filter="PENDING">Осталось · ${total - done}</button>
          <button class="filter-chip ${state.wishlistFilter === "DONE" ? "active" : ""}" data-wl-filter="DONE">Просмотрено · ${done}</button>
        </div>
        <div class="swipe-hint">Свайп по строке для действий</div>
      </div>

      ${visible.length ? `
        <div class="inset-group" id="wishlistSwipeGroup">
          ${visible.map((item) => {
            const m = item.movie;
            const isLiked = m && state.liked.some((x) => x.kpId === m.kpId);
            const sub = m
              ? [m.ratingKp ? m.ratingKp.toFixed(1) : "", m.year || "", m.genres?.[0] || ""].filter(Boolean).join(" · ")
              : (item.searching ? "Ищем в каталоге..." : "Не найдено · свайп или клик для поиска");
            const fgHtml = `
              <div class="inset-row" style="cursor:pointer;" ${m ? `data-play-id="${esc(m.kpId)}"` : `data-wl-retry="${esc(item.id)}"`}>
                <span class="row-left">
                  <button class="wishlist-check ${item.completed ? "done" : ""}" data-wl-toggle="${esc(item.id)}">${item.completed ? "✓" : ""}</button>
                  ${m ? `<img class="wishlist-thumb" src="${esc(m.posterUrl)}" alt="" />` : `<div class="wishlist-thumb"></div>`}
                  <span class="row-text">
                    <span class="row-title" style="${item.completed ? "text-decoration:line-through;color:var(--mauve-text-muted);" : ""}">${esc(m ? m.title : item.rawTitle)}</span>
                    <span class="row-sub">${esc(sub)}</span>
                  </span>
                </span>
                <span class="row-trailing">${m ? "›" : (item.searching ? "…" : "Найти")}</span>
              </div>
            `;
            return renderSwipeRowHtml({
              rowKey: item.id,
              leftAction: {
                action: "toggle_done",
                icon: item.completed ? "↺" : "✓",
                label: item.completed ? "Вернуть" : "Просмотрено",
                tone: "tone-primary"
              },
              rightActions: [
                { action: m ? "play" : "retry", icon: m ? "▶" : "⌕", label: m ? "Смотреть" : "Найти", tone: "tone-play" },
                ...(m ? [{ action: "like", icon: isLiked ? "♥" : "♡", label: isLiked ? "Убрать" : "Лайк", tone: "tone-like" }] : []),
                { action: "delete", icon: "✕", label: "Удалить", tone: "tone-danger" }
              ],
              foregroundHtml: fgHtml
            });
          }).join("")}
        </div>
      ` : `
        <div class="card" style="text-align:center;padding:28px;">
          <div style="font-weight:500;margin-bottom:4px;">Список пуст</div>
          <div class="section-sub">Вставьте названия текстом или нажмите Ctrl+V со скриншотом</div>
        </div>
      `}
    `;
  }

  function renderWatched() {
    return `
      <div class="top-bar">
        <div>
          <div class="page-title">Просмотрено</div>
          <div class="page-sub">Всего: ${state.watched.length} · свайп по строке для действий</div>
        </div>
        <div style="display:flex;align-items:center;gap:10px;">
          ${(state.watched.length || state.liked.length) ? `<button class="btn-secondary" id="openWrappedBtn">✦ Итоги года</button>` : ""}
          <div class="segmented">
            <button class="seg-btn ${state.watchedView === "LIST" ? "active" : ""}" data-watched-view="LIST">Список</button>
            <button class="seg-btn ${state.watchedView === "GRID" ? "active" : ""}" data-watched-view="GRID">Сетка</button>
          </div>
        </div>
      </div>
      ${state.watched.length ? (
        state.watchedView === "GRID"
          ? `<div class="movie-grid">${state.watched.map((m) => renderMovieCardHtml(m)).join("")}</div>`
          : `<div class="inset-group" id="watchedSwipeGroup">
              ${state.watched.map((m) => {
                const isLiked = state.liked.some((x) => x.kpId === m.kpId);
                const sub = [m.ratingKp ? m.ratingKp.toFixed(1) : "", m.year || "", (m.genres || [])[0] || ""].filter(Boolean).join(" · ");
                return renderSwipeRowHtml({
                  rowKey: m.kpId,
                  leftAction: { action: "like", icon: isLiked ? "♥" : "♡", label: isLiked ? "Убрать лайк" : "Нравится", tone: "tone-primary" },
                  rightActions: [
                    { action: "play", icon: "▶", label: "Смотреть", tone: "tone-play" },
                    { action: "wishlist", icon: "+", label: "Желания", tone: "tone-like" },
                    { action: "remove_watched", icon: "✕", label: "Убрать", tone: "tone-danger" }
                  ],
                  foregroundHtml: `
                    <div class="inset-row" style="cursor:pointer;" data-play-id="${esc(m.kpId)}">
                      <span class="row-left">
                        <img class="wishlist-thumb" src="${esc(m.posterUrl)}" alt="" />
                        <span class="row-text">
                          <span class="row-title">${esc(m.title)}</span>
                          <span class="row-sub">${esc(sub)}</span>
                        </span>
                      </span>
                      <span class="row-trailing">${isLiked ? "♥ " : ""}›</span>
                    </div>
                  `
                });
              }).join("")}
            </div>`
      ) : `
        <div class="card" style="text-align:center;padding:28px;">
          <div style="font-weight:500;">Просмотренных пока нет</div>
          <div class="section-sub" style="margin-top:4px;">Отмечайте фильмы на экране плеера или свайпом в списке желаний</div>
        </div>
      `}
    `;
  }

  function renderFavorites() {
    const cols = Array.isArray(state.collections) ? state.collections : [];
    const activeCol = cols.find((c) => c.id === activeCollectionFilterId) || null;
    const shownMovies = activeCol
      ? (activeCol.kpIds || []).map((id) => findMovieById(id) || { kpId: id, title: `Фильм #${id}`, posterUrl: `https://st.kp.yandex.net/images/film_big/${id}.jpg`, year: 0, ratingKp: 0, genres: [] })
      : state.favorites;
    return `
      <div class="top-bar">
        <div>
          <div class="page-title">${activeCol ? `${esc(activeCol.emoji || "🎬")} ${esc(activeCol.name)}` : "Избранное"}</div>
          <div class="page-sub">${activeCol ? `Коллекция · ${shownMovies.length}` : `Сохранённые фильмы · ${state.favorites.length}`}</div>
        </div>
        <div style="display:flex;gap:8px;">
          ${activeCol ? `<button class="btn-secondary" id="deleteActiveCollectionBtn">Удалить папку</button>` : ""}
          <button class="btn-secondary" id="createCollectionBtn">+ Папка</button>
        </div>
      </div>

      <div class="chip-row" style="margin-bottom:14px;">
        <button class="chip-btn ${!activeCol ? "active" : ""}" data-col-filter="">Все (${state.favorites.length})</button>
        ${cols.map((c) => `
          <button class="chip-btn ${activeCol?.id === c.id ? "active" : ""}" data-col-filter="${esc(c.id)}">
            ${esc(c.emoji || "🎬")} ${esc(c.name)} (${(c.kpIds || []).length})
          </button>
        `).join("")}
      </div>

      ${shownMovies.length ? `
        <div class="movie-grid">${shownMovies.map((m) => renderMovieCardHtml(m)).join("")}</div>
      ` : `
        <div class="card" style="text-align:center;padding:28px;">
          <div style="font-weight:500;">${activeCol ? "В папке пока пусто" : "Пока пусто"}</div>
          <div class="section-sub" style="margin-top:4px;">${activeCol ? "Откройте карточку фильма и нажмите «📁 В коллекцию»" : "Сохраняйте фильмы из каталога или плеера"}</div>
        </div>
      `}
    `;
  }

  function getInitials(name) {
    return String(name || "")
      .trim()
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((p) => p[0].toUpperCase())
      .join("") || "?";
  }

  function computeMatchForMovie(movie) {
    const seeds = [...state.liked, ...state.favorites, ...state.watched];
    const genreSet = new Set(seeds.flatMap((m) => m.genres || []));
    const overlap = (movie.genres || []).filter((g) => genreSet.has(g)).length;
    const ratingBonus = Math.round(((movie.ratingKp || 7.6) - 6.0) * 5);
    return Math.min(98, Math.max(76, 74 + overlap * 7 + ratingBonus));
  }

  function renderMovieDetail() {
    const movie = state.detailMovie || CURATED[0];
    const details = movieDetailsCache[movie.kpId];
    const cast = (details?.cast?.length ? details.cast : CURATED_CAST[movie.kpId]) || [];
    const synopsis = (details?.synopsis && details.synopsis.length > (movie.synopsis || "").length)
      ? details.synopsis
      : (movie.synopsis || "");
    const isFav = state.favorites.some((m) => m.kpId === movie.kpId);
    const isLiked = state.liked.some((m) => m.kpId === movie.kpId);
    const isWatched = state.watched.some((m) => m.kpId === movie.kpId);
    const isInWl = state.wishlist.some((w) => w.movie?.kpId === movie.kpId);
    const matchPct = computeMatchForMovie(movie);
    const related = CURATED
      .filter((m) => m.kpId !== movie.kpId)
      .sort((a, b) => {
        const scoreA = (a.genres || []).filter((g) => (movie.genres || []).includes(g)).length;
        const scoreB = (b.genres || []).filter((g) => (movie.genres || []).includes(g)).length;
        return scoreB - scoreA;
      })
      .slice(0, 8);
    const isLoadingCast = movieDetailsLoadingKpId === movie.kpId && !cast.length;

    return `
      <div class="detail-shell">
        <div class="detail-hero">
          <img class="detail-hero-backdrop" src="${esc(movie.posterUrl)}" alt="${esc(movie.title)}" />
          <div class="detail-hero-fade"></div>

          <div class="detail-top-actions">
            <button class="detail-circle-btn" id="detailBackBtn" title="Назад">‹</button>
            <div style="display:flex;gap:10px;">
              <button class="detail-circle-btn ${isLiked ? "active" : ""}" id="detailLikeBtn" title="Нравится">${isLiked ? "♥" : "♡"}</button>
              <button class="detail-circle-btn" id="detailShareBtn" title="Поделиться">${shareCopiedKpId === movie.kpId ? "✓" : "↗"}</button>
              <button class="detail-circle-btn ${isFav ? "active" : ""}" id="detailFavBtn" title="Избранное">${isFav ? "⚑" : "⚐"}</button>
            </div>
          </div>

          <div class="detail-hero-bottom">
            <div class="detail-title">${esc(movie.title)}</div>
            <div class="detail-meta-pills">
              ${movie.ratingKp ? `<span class="detail-rating-val">${movie.ratingKp.toFixed(1)}</span><span class="detail-kp-badge">КП</span>` : ""}
              ${movie.year ? `<span class="detail-pill">${esc(movie.year)}</span>` : ""}
              ${movie.duration ? `<span class="detail-pill">${esc(movie.duration)}</span>` : ""}
              <span class="detail-pill">${movie.mediaType === "SERIES" ? "Сериал" : "Фильм"}</span>
              <span class="detail-pill">4K · HDR</span>
            </div>
          </div>
        </div>

        <div class="detail-cta-grid">
          <button class="btn-primary" id="detailWatchBtn" style="height:48px;font-size:15px;">▶ ${movie.mediaType === "SERIES" ? "Смотреть сериал" : "Смотреть фильм"}</button>
          ${(() => {
            const dl = findDownloadForKpId(movie.kpId);
            if (dl?.status === "completed") {
              return `<button class="btn-primary" id="detailOfflinePlayBtn" style="height:48px;">▶ Офлайн (${esc(formatBytesRu(dl.totalBytes))})</button>`;
            }
            if (dl?.status === "downloading") {
              return `<button class="btn-secondary active" id="detailDownloadBtn" style="height:48px;">↓ ${Math.round((dl.progress || 0) * 100)}% (Отмена)</button>`;
            }
            return `<button class="btn-secondary" id="detailDownloadBtn" style="height:48px;">↓ Скачать</button>`;
          })()}
          <button class="btn-secondary" id="detailTrailerBtn" style="height:48px;">▷ Трейлер</button>
          <button class="btn-secondary ${isInWl ? "active" : ""}" id="detailWishlistBtn" style="height:48px;">${isInWl ? "✓ В желаниях" : "+ В желания"}</button>
          <button class="btn-secondary" id="detailCollectionBtn" style="height:48px;">📁 В коллекцию</button>
        </div>

        <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;">
          <div class="section-sub">${esc((movie.genres || []).join(" · "))}</div>
          <button class="filter-chip ${isWatched ? "active" : ""}" id="detailWatchedBtn">
            ${isWatched ? "✓ Просмотрено" : "Отметить просмотренным"}
          </button>
        </div>

        ${(() => {
          const myScore = state.userRatings?.[movie.kpId] || null;
          return `
            <div class="rating-card">
              <div class="rating-header">
                <div style="font-size:14px;font-weight:600;">Моя оценка</div>
                <div style="display:flex;align-items:center;gap:10px;">
                  <span style="font-size:13px;font-weight:500;color:${myScore ? "var(--mauve-accent)" : "var(--mauve-text-secondary)"};">
                    ${myScore ? `${myScore} / 10` : "Не оценено"}
                  </span>
                  ${myScore ? `<button id="detailClearRatingBtn" style="font-size:12px;color:var(--mauve-text-muted);cursor:pointer;">Сбросить</button>` : ""}
                </div>
              </div>
              <div class="rating-pills">
                ${[1,2,3,4,5,6,7,8,9,10].map((n) => `
                  <button class="rating-pill ${myScore === n ? "active" : ""}" data-rate-score="${n}">${n}</button>
                `).join("")}
              </div>
            </div>
          `;
        })()}

        ${movie.mediaType === "SERIES" ? renderSeriesTrackerCard(movie.kpId) : ""}
        ${renderTimecodeNotesCard(movie.kpId)}

        ${synopsis ? `<div class="detail-synopsis">${esc(synopsis)}</div>` : ""}

        ${cast.length || isLoadingCast ? `
          <div>
            <div class="section-title" style="margin-bottom:12px;">В главных ролях</div>
            <div class="detail-cast-row">
              ${cast.length ? cast.map((actor) => `
                <div class="cast-card">
                  <div class="cast-avatar">
                    ${actor.photoUrl
                      ? `<img src="${esc(actor.photoUrl)}" alt="${esc(actor.name)}" loading="lazy" onerror="this.remove();" />`
                      : esc(getInitials(actor.name))}
                  </div>
                  <div class="cast-name">${esc(actor.name)}</div>
                  ${actor.role ? `<div class="cast-role">${esc(actor.role)}</div>` : ""}
                </div>
              `).join("") : `
                <div class="section-sub">Загружаем актёрский состав...</div>
              `}
            </div>
          </div>
        ` : ""}

        <div>
          <div class="section-title" style="margin-bottom:12px;">Похожие фильмы</div>
          <div class="detail-similar-row">
            ${related.map((r) => `
              <div class="detail-similar-card" data-detail-id="${esc(r.kpId)}">
                <img src="${esc(r.posterUrl)}" alt="${esc(r.title)}" loading="lazy" />
                <div class="detail-similar-label">${esc(r.title)}</div>
              </div>
            `).join("")}
          </div>
        </div>

        <button class="detail-ai-bar" id="detailAiMatchBtn">
          <span>◎ &nbsp;KinoAI: Подходит вам на <strong style="color:var(--mauve-accent);">${matchPct}%</strong> по вкусам</span>
          <span style="color:var(--mauve-text-muted);">›</span>
        </button>
      </div>
    `;
  }

  function renderDownloads() {
    const completed = offlineDownloads.filter((d) => d.status === "completed");
    const totalBytes = completed.reduce((acc, d) => acc + (Number(d.totalBytes) || 0), 0);
    return `
      <div class="top-bar">
        <div>
          <div style="font-size:24px;font-weight:700;">Загрузки (Офлайн)</div>
          <div class="section-sub">${completed.length} фильмов сохранено на диске · ${esc(formatBytesRu(totalBytes))}</div>
        </div>
        <button class="btn-secondary" id="refreshDownloadsBtn">↻ Обновить</button>
      </div>
      ${offlineDownloads.length ? `
        <div class="inset-group">
          ${offlineDownloads.map((d) => {
            const pct = Math.round((Number(d.progress) || 0) * 100);
            const statusText = d.status === "completed"
              ? `Офлайн · ${d.quality || 720}p · ${formatBytesRu(d.totalBytes)}`
              : d.status === "downloading"
                ? `Скачивание ${pct}% · ${formatBytesRu(d.downloadedBytes)}${d.totalBytes ? ` / ${formatBytesRu(d.totalBytes)}` : ""}`
                : `Ошибка: ${d.error || "прервано"}`;
            return `
              <div class="inset-row with-icon" style="cursor:default;">
                <span class="row-left">
                  <img class="wishlist-thumb" src="${esc(d.posterUrl)}" alt="" />
                  <span class="row-text">
                    <span class="row-title">${esc(d.title)}</span>
                    <span class="row-sub">${esc(statusText)}${d.audioName ? ` · ${esc(d.audioName)}` : ""}</span>
                  </span>
                </span>
                <span style="display:flex;gap:8px;align-items:center;">
                  ${d.status === "completed" ? `<button class="btn-primary" data-dl-play="${esc(d.id)}" style="padding:7px 14px;font-size:13px;">▶ Смотреть</button>` : ""}
                  ${d.status === "downloading" ? `<button class="btn-secondary" data-dl-cancel="${esc(d.id)}" style="padding:7px 12px;font-size:13px;">Отмена</button>` : ""}
                  ${d.status !== "downloading" ? `<button class="btn-secondary" data-dl-del="${esc(d.id)}" style="padding:7px 12px;font-size:13px;">Удалить</button>` : ""}
                </span>
              </div>
            `;
          }).join("")}
        </div>
      ` : `
        <div class="card" style="text-align:center;padding:34px;">
          <div style="font-size:17px;font-weight:600;">Нет скачанных фильмов</div>
          <div class="section-sub" style="margin-top:6px;">Откройте любой фильм и нажмите «↓ Скачать», чтобы смотреть его без интернета.</div>
        </div>
      `}
    `;
  }

  function renderPlayer() {
    const movie = state.activePlayerMovie;
    if (!movie) return renderCatalog();
    const isLiked = state.liked.some((m) => m.kpId === movie.kpId);
    const isWatched = state.watched.some((m) => m.kpId === movie.kpId);
    const isFav = state.favorites.some((m) => m.kpId === movie.kpId);
    const isInWl = state.wishlist.some((w) => w.movie?.kpId === movie.kpId);
    const related = CURATED.filter((m) => m.kpId !== movie.kpId).slice(0, 6);
    const offlineItem = activeOfflinePlaybackItem && String(activeOfflinePlaybackItem.kpId) === String(movie.kpId)
      ? activeOfflinePlaybackItem
      : null;
    const activeStream = playerStreams.find((s) => s.id === activeStreamId) || playerStreams[0] || null;
    const isAutoMode = (state.sourceMode || "auto") !== "manual";
    const isNativeVideo = Boolean(offlineItem || activeStream?.mode === "video");
    const videoSrc = offlineItem
      ? `/api/downloads/file/${encodeURIComponent(offlineItem.id)}`
      : (activeStream?.mode === "video" ? activeStream.embedUrl : "");

    return `
      <div class="top-bar">
        <div style="display:flex;align-items:center;gap:12px;">
          <button class="btn-secondary" id="playerMinimizeBtn">← Мини-плеер</button>
          <div>
            <div style="font-size:18px;font-weight:600;">${esc(movie.title)}</div>
            <div class="section-sub">${
              offlineItem
                ? `Офлайн-файл · ${offlineItem.quality || 720}p (${formatBytesRu(offlineItem.totalBytes)})`
                : (activeStream
                    ? `${isAutoMode ? "Автоподбор" : "Ручной"}: ${esc(activeStream.label)}`
                    : (playerStreamsLoading ? "Подбираем рабочий поток..." : "Встроенный плеер"))
            }</div>
          </div>
        </div>
        ${!offlineItem && activeStream && isSafeStreamUrl(activeStream.directUrl, false) ? `<a class="btn-secondary" href="${esc(activeStream.directUrl)}" target="_blank" rel="noopener noreferrer" style="text-decoration:none;">Открыть отдельно ↗</a>` : ""}
      </div>

      <div class="player-layout">
        <div>
          <div class="player-frame-wrap" id="playerFrameHost">
            ${isNativeVideo && videoSrc ? `
              <video
                id="playerVideo"
                src="${esc(videoSrc)}"
                controls
                autoplay
                playsinline
                style="width:100%;height:100%;background:#000;object-fit:contain;"
              ></video>
            ` : (activeStream && isSafeStreamUrl(activeStream.embedUrl, true) ? `
              <iframe
                id="playerIframe"
                src="${esc(activeStream.embedUrl)}"
                allowfullscreen
                allow="autoplay; fullscreen; encrypted-media; picture-in-picture"
                sandbox="allow-scripts allow-same-origin allow-forms allow-presentation"
                referrerpolicy="no-referrer"
              ></iframe>
            ` : `
              <div class="player-loading-overlay">
                <div>${playerStreamsLoading ? "Автоподбор рабочего потока без рекламы..." : esc(playerStreamError || "Нет доступных потоков")}</div>
                ${!playerStreamsLoading ? `<button class="btn-primary" id="retryStreamsBtn">Повторить</button>` : ""}
              </div>
            `)}
          </div>

          ${!offlineItem && playerStreams.length ? `
            <div class="stream-bar">
              <button class="stream-chip ${isAutoMode ? "active" : ""}" id="playerSourceModeToggleBtn" title="Переключить Автоподбор / Ручной режим">
                ${isAutoMode ? "⚡ Авто" : "✋ Ручной"}
              </button>
              ${playerStreams.map((s) => `
                <button class="stream-chip ${s.id === activeStream?.id ? "active" : ""}" data-stream-id="${esc(s.id)}">
                  ${s.healthy ? "✓ " : "✕ "}${esc(s.label)}${s.latencyMs ? ` · ${s.latencyMs} мс` : ""}
                </button>
              `).join("")}
              ${playerStreams.length > 1 ? `<button class="stream-chip" id="playerNextStreamBtn">⇄ Другой</button>` : ""}
            </div>
          ` : ""}

          <div class="player-actions">
            <button class="btn-primary" id="playerFullscreenBtn">На весь экран</button>
            <button class="btn-secondary ${isAlwaysOnTop ? "active" : ""}" id="playerPinTopBtn">${isAlwaysOnTop ? "📌 Поверх окон: Вкл" : "📌 Поверх окон"}</button>
            ${activeStream?.directUrl ? `<button class="btn-secondary" id="playerExternalBtn">🎬 MPV / VLC</button>` : ""}
            <button class="btn-secondary ${isLiked ? "active" : ""}" id="playerLikeBtn">${isLiked ? "♥ Нравится" : "♡ Лайк"}</button>
            <button class="btn-secondary ${isWatched ? "active" : ""}" id="playerWatchedBtn">${isWatched ? "✓ Просмотрено" : "Отметить просмотр"}</button>
            <button class="btn-secondary ${isInWl ? "active" : ""}" id="playerWishlistBtn">${isInWl ? "В желаниях" : "В желания"}</button>
            <button class="btn-secondary ${isFav ? "active" : ""}" id="playerFavBtn">${isFav ? "В избранном" : "Сохранить"}</button>
            <button class="btn-secondary" id="playerAddNoteBtn">📝 Заметка</button>
            <button class="btn-secondary" id="playerReloadBtn">Обновить</button>
          </div>

          <div class="card" style="margin-top:16px;">
            <div style="font-size:20px;font-weight:600;margin-bottom:4px;">${esc(movie.title)}</div>
            <div class="section-sub" style="margin-bottom:10px;">${esc([movie.ratingKp ? movie.ratingKp.toFixed(1) : "", movie.year || "", movie.duration || "", (movie.genres || []).join(" · ")].filter(Boolean).join(" · "))}</div>
            <div style="font-size:13.5px;color:var(--mauve-text-secondary);">${esc(movie.synopsis || "")}</div>
          </div>
        </div>

        <div class="inset-section">
          <div class="inset-label">Смотрите также</div>
          <div class="inset-group">
            ${related.map((r) => `
              <button class="inset-row with-icon" data-play-id="${esc(r.kpId)}">
                <span class="row-left">
                  <img class="wishlist-thumb" src="${esc(r.posterUrl)}" alt="" />
                  <span class="row-text">
                    <span class="row-title">${esc(r.title)}</span>
                    <span class="row-sub">${esc([r.ratingKp.toFixed(1), r.year].join(" · "))}</span>
                  </span>
                </span>
              </button>
            `).join("")}
          </div>
        </div>
      </div>
    `;
  }

  let cmdkQuery = "";
  let rouletteFilter = "ALL";
  let roulettePick = null;
  let rouletteSkipped = new Set();

  function pickRouletteMovie() {
    const wlPool = state.wishlist.filter((w) => !w.completed && w.movie).map((w) => w.movie);
    const base = wlPool.length >= 2 ? wlPool : CURATED;
    const filtered = base.filter((m) => {
      if (rouletteSkipped.has(m.kpId)) return false;
      if (rouletteFilter === "FILM") return m.mediaType === "FILM";
      if (rouletteFilter === "SERIES") return m.mediaType === "SERIES";
      if (rouletteFilter === "TOP") return (m.ratingKp || 0) >= 8.0;
      return true;
    });
    if (!filtered.length) return null;
    return filtered[Math.floor(Math.random() * filtered.length)];
  }

  function renderModal() {
    const host = document.getElementById("modalHost");
    if (!activeModal) {
      if (host.classList.contains("hidden")) return;
      host.classList.add("hidden");
      host.innerHTML = "";
      return;
    }
    host.classList.remove("hidden");

    if (activeModal === "cmdk") {
      const q = cmdkQuery.trim();
      const isCmd = q.startsWith(">");
      const isActor = q.startsWith("@");
      const isAi = q.startsWith("?");
      const term = (isCmd || isActor || isAi ? q.slice(1) : q).trim().toLowerCase();
      const swapped = swapKeyboardLayout(term);

      const commands = [
        { id: "tab:catalog", title: "Каталог", sub: "Перейти на главный экран (Alt+1)" },
        { id: "tab:wishlist", title: "Список желаний", sub: "Перейти к вишлисту (Alt+2)" },
        { id: "tab:watched", title: "Просмотрено", sub: "История и итоги года (Alt+3)" },
        { id: "tab:favorites", title: "Избранное", sub: "Сохранённые фильмы (Alt+4)" },
        { id: "act:roulette", title: "Киновечер-рулетка", sub: "Случайный выбор фильма на вечер" },
        { id: "act:wrapped", title: "Итоги года (Mauve Wrapped)", sub: "Топ жанров, оценки и статистика" },
        { id: "act:sync", title: "Синхронизировать с облаком", sub: "Обновить библиотеку с Android" },
        { id: "act:updates", title: "Проверить обновления", sub: "Сравнить с GitHub Releases" },
        { id: "act:eco", title: "Переключить Эко-режим", sub: `Текущий: ${state.perfProfile || "AUTO"}` },
        { id: "act:winter", title: "Переключить Зимний режим", sub: state.winterMode ? "Включён" : "Выключен" }
      ];

      let bodyHtml = "";
      if (isAi) {
        bodyHtml = `
          <div class="inset-group">
            <button class="inset-row" data-cmdk-ai="${esc(term)}">
              <span class="row-text">
                <span class="row-title">✦ Спросить KinoAI: «${esc(term || "подбери фильм на вечер")}»</span>
                <span class="row-sub">Откроет AI-подбор и сразу запустит поиск</span>
              </span>
              <span class="row-trailing">Enter</span>
            </button>
          </div>
        `;
      } else if (isCmd) {
        const matchedCmds = commands.filter((c) => !term || c.title.toLowerCase().includes(term) || c.sub.toLowerCase().includes(term));
        bodyHtml = `
          <div class="inset-group">
            ${matchedCmds.map((c) => `
              <button class="inset-row" data-cmdk-cmd="${esc(c.id)}">
                <span class="row-text">
                  <span class="row-title">${esc(c.title)}</span>
                  <span class="row-sub">${esc(c.sub)}</span>
                </span>
                <span class="row-trailing">›</span>
              </button>
            `).join("")}
          </div>
        `;
      } else {
        const allMovies = [...new Map([...state.recent, ...state.favorites, ...state.watched, ...CURATED].map((m) => [m.kpId, m])).values()];
        const hits = allMovies.filter((m) => {
          if (!term) return true;
          if (isActor) {
            const cast = (CURATED_CAST[m.kpId] || []).map((c) => c.name.toLowerCase()).join(" ");
            return cast.includes(term) || (swapped && cast.includes(swapped));
          }
          return movieMatchesSmartText(m, term, swapped);
        }).slice(0, 8);

        bodyHtml = `
          ${hits.length ? `
            <div class="inset-section">
              <div class="inset-label">${isActor ? "Фильмы по актёрам" : "Фильмы и сериалы"}</div>
              <div class="inset-group">
                ${hits.map((m) => {
                  const prog = state.progressMap[m.kpId];
                  const pct = prog && prog.durationSeconds > 60 ? Math.round((prog.positionSeconds / prog.durationSeconds) * 100) : 0;
                  return `
                    <button class="inset-row" data-cmdk-movie="${esc(m.kpId)}">
                      <span class="row-left">
                        <img class="wishlist-thumb" src="${esc(m.posterUrl)}" alt="" />
                        <span class="row-text">
                          <span class="row-title">${esc(m.title)}</span>
                          <span class="row-sub">${[m.ratingKp ? `★ ${m.ratingKp.toFixed(1)}` : "", m.year || "", pct > 2 ? `Прогресс ${pct}%` : ""].filter(Boolean).join(" · ")}</span>
                        </span>
                      </span>
                      <span class="row-trailing">›</span>
                    </button>
                  `;
                }).join("")}
              </div>
            </div>
          ` : `<div class="section-sub" style="padding:8px 4px;">Ничего не найдено. Попробуйте > команды, @ актёр или ? AI.</div>`}
        `;
      }

      host.innerHTML = `
        <div class="modal-sheet" style="max-width:600px;">
          <div class="top-bar">
            <div>
              <div style="font-size:18px;font-weight:600;">Командная палитра</div>
              <div class="section-sub">Фильмы · &gt; команды · @ актёры · ? KinoAI · Esc закрыть</div>
            </div>
            <button class="btn-secondary" id="closeModalBtn">Esc</button>
          </div>
          <div class="search-box" style="max-width:none;">
            <span style="color:var(--mauve-text-muted)">⌘</span>
            <input id="cmdkInput" type="text" placeholder="Название, > команда, @ актёр или ? запрос для AI..." value="${esc(cmdkQuery)}" />
          </div>
          ${bodyHtml}
        </div>
      `;
    } else if (activeModal === "roulette") {
      if (!roulettePick) roulettePick = pickRouletteMovie();
      const pick = roulettePick;
      host.innerHTML = `
        <div class="modal-sheet" style="max-width:520px;">
          <div class="top-bar">
            <div>
              <div style="font-size:20px;font-weight:600;">Киновечер-рулетка</div>
              <div class="section-sub">Случайный выбор из желаний или каталога</div>
            </div>
            <button class="btn-secondary" id="closeModalBtn">Закрыть</button>
          </div>
          <div class="chip-row">
            ${[["ALL", "Все"], ["FILM", "Фильмы"], ["SERIES", "Сериалы"], ["TOP", "8.0+"]].map(([id, lbl]) => `
              <button class="chip-btn ${rouletteFilter === id ? "active" : ""}" data-rl-filter="${id}">${lbl}</button>
            `).join("")}
          </div>
          ${pick ? `
            <div class="card" style="display:flex;gap:14px;align-items:center;">
              <img src="${esc(pick.posterUrl)}" alt="" style="width:92px;aspect-ratio:2/3;object-fit:cover;border-radius:12px;" />
              <div style="flex:1;min-width:0;display:flex;flex-direction:column;gap:5px;">
                <div style="font-size:11px;color:var(--mauve-accent);font-weight:600;">ВЫБОР НА ВЕЧЕР</div>
                <div style="font-size:18px;font-weight:700;">${esc(pick.title)}</div>
                <div class="section-sub">${[pick.ratingKp ? `★ ${pick.ratingKp.toFixed(1)}` : "", pick.year || "", (pick.genres || []).slice(0, 2).join(" · ")].filter(Boolean).join(" · ")}</div>
              </div>
            </div>
            <button class="btn-primary full" id="rlPlayBtn">▶ Смотреть сейчас</button>
            <div style="display:flex;gap:10px;">
              <button class="btn-secondary full" id="rlSpinBtn">🎲 Крутить ещё</button>
              <button class="btn-secondary full" id="rlSkipBtn">Отложить</button>
            </div>
          ` : `<div class="section-sub">Нет подходящих фильмов под выбранный фильтр.</div>`}
        </div>
      `;
    } else if (activeModal === "handoff") {
      const info = handoffInfoCache;
      const ips = info?.ips || [];
      const primaryAddr = ips.length ? `${ips[0]}:${info.port || 4177}` : `127.0.0.1:${info?.port || 4177}`;
      const incoming = info?.handoff;
      host.innerHTML = `
        <div class="modal-sheet" style="max-width:520px;">
          <div class="top-bar">
            <div>
              <div style="font-size:20px;font-weight:600;">Handoff (Wi-Fi)</div>
              <div class="section-sub">Мгновенная передача фильма между Android, iPad и ПК</div>
            </div>
            <button class="btn-secondary" id="closeModalBtn">Закрыть</button>
          </div>
          <div class="card" style="display:flex;flex-direction:column;gap:10px;">
            <div class="section-sub">Введите эти данные в Mauve на Android (боковое меню → Handoff с Mauve PC) или на iPad:</div>
            <div style="display:flex;justify-content:space-between;align-items:center;padding:10px 12px;border-radius:10px;background:rgba(255,255,255,0.04);">
              <span class="section-sub">Адрес ПК</span>
              <strong style="font-size:15px;letter-spacing:0.3px;">${esc(primaryAddr)}</strong>
            </div>
            <div style="display:flex;justify-content:space-between;align-items:center;padding:10px 12px;border-radius:10px;background:rgba(255,255,255,0.04);">
              <span class="section-sub">PIN сопряжения</span>
              <strong style="font-size:20px;letter-spacing:3px;color:var(--mauve-accent);">${esc(info?.pin || "------")}</strong>
            </div>
            ${ips.length > 1 ? `<div class="section-sub">Другие интерфейсы: ${esc(ips.slice(1).map((ip) => `${ip}:${info.port || 4177}`).join(", "))}</div>` : ""}
            <div style="display:flex;gap:8px;margin-top:4px;">
              <button class="btn-secondary" id="handoffCopyBtn" style="flex:1;">Копировать адрес и PIN</button>
              <button class="btn-secondary" id="handoffRotatePinBtn">Обновить PIN</button>
            </div>
          </div>
          ${incoming ? `
            <div class="card" style="display:flex;justify-content:space-between;align-items:center;gap:12px;">
              <div>
                <div style="font-size:14px;font-weight:600;">${esc(incoming.title)}</div>
                <div class="section-sub">От: ${esc(incoming.fromDevice || "Устройство")}${incoming.positionSeconds > 0 ? ` · ${formatDurationClock(incoming.positionSeconds)}` : ""}</div>
              </div>
              <button class="btn-primary" id="handoffOpenLatestBtn">▶ Открыть</button>
            </div>
          ` : `<div class="section-sub" style="padding:4px;">Пока нет входящих передач. Нажмите «На ПК» в Mauve на телефоне или iPad.</div>`}
        </div>
      `;
    } else if (activeModal === "wrapped") {
      const allSig = [...new Map([...state.watched, ...state.liked, ...state.favorites].map((m) => [m.kpId, m])).values()];
      const filmsCnt = state.watched.filter((m) => m.mediaType !== "SERIES").length;
      const seriesCnt = state.watched.filter((m) => m.mediaType === "SERIES").length;
      const ratingVals = Object.values(state.userRatings || {}).filter((n) => n >= 1 && n <= 10);
      const avgMy = ratingVals.length ? (ratingVals.reduce((a, b) => a + b, 0) / ratingVals.length).toFixed(1) : "—";
      const kpVals = state.watched.map((m) => Number(m.ratingKp || 0)).filter((n) => n > 0);
      const avgKp = kpVals.length ? (kpVals.reduce((a, b) => a + b, 0) / kpVals.length).toFixed(1) : "—";
      const wlPct = state.wishlist.length ? Math.round((state.wishlist.filter((w) => w.completed).length / state.wishlist.length) * 100) : 0;
      const genreCounts = {};
      allSig.forEach((m) => (m.genres || []).forEach((g) => {
        if (g !== "Фильм" && g !== "Сериал") genreCounts[g] = (genreCounts[g] || 0) + 1;
      }));
      const topGenres = Object.entries(genreCounts).sort((a, b) => b[1] - a[1]).slice(0, 3);
      const totalGenreHits = Math.max(1, topGenres.reduce((s, [, c]) => s + c, 0));
      const topFav = [...allSig].sort((a, b) =>
        ((state.userRatings[b.kpId] || 0) * 10 + (b.ratingKp || 0)) - ((state.userRatings[a.kpId] || 0) * 10 + (a.ratingKp || 0))
      )[0];

      host.innerHTML = `
        <div class="modal-sheet" style="max-width:540px;">
          <div class="top-bar">
            <div>
              <div style="font-size:11px;letter-spacing:0.12em;color:var(--mauve-accent);font-weight:700;">MAUVE WRAPPED</div>
              <div style="font-size:21px;font-weight:700;">Ваши киноитоги</div>
            </div>
            <button class="btn-secondary" id="closeModalBtn">Готово</button>
          </div>
          <div class="account-metrics-row" style="border-top:none;background:var(--mauve-surface);border-radius:14px;border:1px solid var(--mauve-border);">
            <div><div class="account-metric-val">${state.watched.length}</div><div class="account-metric-lbl">Просмотрено</div></div>
            <div><div class="account-metric-val">${filmsCnt}/${seriesCnt}</div><div class="account-metric-lbl">Фильм/сер.</div></div>
            <div><div class="account-metric-val">${avgMy}</div><div class="account-metric-lbl">Ваша ср.</div></div>
            <div><div class="account-metric-val">${wlPct}%</div><div class="account-metric-lbl">Желания</div></div>
          </div>
          <div class="section-sub">Средний рейтинг Кинопоиска в истории: <b>${avgKp}</b></div>
          ${topGenres.length ? `
            <div class="inset-section">
              <div class="inset-label">Топ-3 жанра</div>
              <div class="card" style="display:flex;flex-direction:column;gap:10px;">
                ${topGenres.map(([g, c]) => `
                  <div>
                    <div style="display:flex;justify-content:space-between;font-size:13px;margin-bottom:4px;">
                      <span>${esc(g)}</span><span style="color:var(--mauve-accent);">${c}</span>
                    </div>
                    <div class="progress-track"><div class="progress-fill" style="width:${Math.max(12, Math.round((c / totalGenreHits) * 100))}%"></div></div>
                  </div>
                `).join("")}
              </div>
            </div>
          ` : ""}
          ${topFav ? `
            <div class="inset-section">
              <div class="inset-label">Главный фаворит</div>
              <div class="inset-group">
                <button class="inset-row" data-wrapped-open="${esc(topFav.kpId)}">
                  <span class="row-left">
                    <img class="wishlist-thumb" src="${esc(topFav.posterUrl)}" alt="" />
                    <span class="row-text">
                      <span class="row-title">${esc(topFav.title)}</span>
                      <span class="row-sub">${state.userRatings[topFav.kpId] ? `Ваша оценка: ${state.userRatings[topFav.kpId]}/10` : `КП ${(topFav.ratingKp || 0).toFixed(1)}`}</span>
                    </span>
                  </span>
                  <span class="row-trailing">›</span>
                </button>
              </div>
            </div>
          ` : ""}
        </div>
      `;
    } else if (activeModal === "onboarding") {
      host.innerHTML = `
        <div class="modal-sheet">
          <div style="display:flex;align-items:center;gap:10px;">
            <img src="./mauve-icon.svg" class="brand-icon" alt="Mauve" />
            <span style="color:var(--mauve-accent);font-weight:600;">Mauve</span>
          </div>
          <div>
            <div style="font-size:26px;font-weight:600;letter-spacing:-0.02em;margin-bottom:6px;">Добро пожаловать</div>
            <div class="section-sub">Войдите в аккаунт для синхронизации с телефоном и выберите основу рекомендаций.</div>
          </div>
          <div class="inset-section">
            <div class="inset-label">Аккаунт и облако</div>
            <div class="inset-group">
              ${!authSession ? `
                <button class="inset-row" id="obSignInBtn">
                  <span class="row-text">
                    <span class="row-title">Войти в аккаунт</span>
                    <span class="row-sub">Восстановить фильмы, оценки и прогресс с телефона</span>
                  </span>
                  <span class="row-trailing">Вход ›</span>
                </button>
                <button class="inset-row" id="obRegisterBtn">
                  <span class="row-text">
                    <span class="row-title" style="color:var(--mauve-accent);">Создать аккаунт</span>
                    <span class="row-sub">Бесплатная синхронизация ПК и телефона</span>
                  </span>
                  <span class="row-trailing" style="color:var(--mauve-accent);">Новый ›</span>
                </button>
              ` : `
                <div class="inset-row">
                  <span class="row-text">
                    <span class="row-title">${esc((authSession.displayName || "").trim() || authSession.email)}</span>
                    <span class="row-sub">${esc(authSession.email)} · Устройство запомнено</span>
                  </span>
                  <span class="checkmark">✓</span>
                </div>
              `}
            </div>
          </div>
          <div class="inset-section">
            <div class="inset-label">Откуда брать рекомендации?</div>
            <div class="inset-group">
              <button class="inset-row" data-ob-basis="WATCHED">
                <span class="row-text">
                  <span class="row-title">По истории просмотров</span>
                  <span class="row-sub">На основе фильмов и сериалов, которые вы уже посмотрели.</span>
                </span>
                ${state.basis === "WATCHED" ? `<span class="checkmark">✓</span>` : ""}
              </button>
              <button class="inset-row" data-ob-basis="LIKED">
                <span class="row-text">
                  <span class="row-title">По лайкам и избранному</span>
                  <span class="row-sub">На основе фильмов с лайком и сохранённых в избранное.</span>
                </span>
                ${state.basis === "LIKED" ? `<span class="checkmark">✓</span>` : ""}
              </button>
            </div>
          </div>
          <div class="inset-section">
            <div class="inset-label">Модель подбора</div>
            <div class="inset-group">
              <button class="inset-row" data-ob-model="KINO_AI">
                <span class="row-text">
                  <span class="row-title">KinoAI</span>
                  <span class="row-sub">Встроенная, без ключа</span>
                </span>
                ${state.aiModel === "KINO_AI" ? `<span class="checkmark">✓</span>` : ""}
              </button>
              <button class="inset-row" data-ob-model="GEMINI">
                <span class="row-text">
                  <span class="row-title">Gemini 2.5 Flash</span>
                  <span class="row-sub">Google LLM · по описанию</span>
                </span>
                ${state.aiModel === "GEMINI" ? `<span class="checkmark">✓</span>` : ""}
              </button>
            </div>
          </div>
          <button class="btn-primary full" id="obDoneBtn">${authSession ? "Продолжить" : "Продолжить без аккаунта"}</button>
        </div>
      `;
    } else if (activeModal === "appearance") {
      const isLight = isLightUiActive();
      const activeThemeObj = THEMES.find((t) => t.id === state.theme) || THEMES[0];
      const newThemes = THEMES.filter((t) => t.isNew);
      const classicThemes = THEMES.filter((t) => !t.isNew);
      const newAccents = ACCENTS.filter((a) => a.isNew);
      const classicAccents = ACCENTS.filter((a) => !a.isNew);
      const activeBgId = state.background || "default";

      const renderThemeRow = (t) => `
        <button class="inset-row" data-set-theme="${t.id}">
          <span class="row-left">
            <span class="theme-mini-swatch" style="background:${t.canvas};">
              <span class="theme-mini-swatch-surface" style="background:${t.surface};"></span>
              <span class="theme-mini-swatch-dot" style="background:${t.dot};"></span>
            </span>
            <span class="row-text">
              <span class="row-title">${t.title}</span>
              <span class="row-sub">${t.subtitle}</span>
            </span>
          </span>
          ${state.theme === t.id ? `<span class="checkmark">✓</span>` : ""}
        </button>
      `;

      const renderAccentGrid = (list) => `
        <div class="accent-grid" style="grid-template-columns:repeat(4,1fr);">
          ${list.map((a) => {
            const bg = isLight ? a.light : a.dark;
            const fg = isLight ? "#FFFFFF" : a.onDark;
            return `
              <button class="accent-item" data-set-accent="${a.id}">
                <span class="accent-orb ${state.accent === a.id ? "selected" : ""}" style="background:${bg};color:${fg};">${state.accent === a.id ? "✓" : ""}</span>
                <span style="font-size:12px;color:${state.accent === a.id ? "var(--mauve-text-primary)" : "var(--mauve-text-secondary)"};">${a.title}</span>
              </button>
            `;
          }).join("")}
        </div>
      `;

      host.innerHTML = `
        <div class="modal-sheet">
          <div class="top-bar">
            <div>
              <div style="font-size:20px;font-weight:600;">Оформление</div>
              <div class="section-sub">Темы, цвет фона и акценты</div>
            </div>
            <button class="btn-secondary" id="closeModalBtn">Готово</button>
          </div>

          <div class="inset-section">
            <div class="inset-label">Атмосфера</div>
            <div class="inset-group">
              <button class="inset-row" id="modalToggleWinterBtn">
                <span class="row-text">
                  <span class="row-title">Зимний режим</span>
                  <span class="row-sub">Снег в интерфейсе и новогодняя ёлочка (кроме плеера)</span>
                </span>
                ${state.winterMode ? `<span class="checkmark">✓</span>` : ""}
              </button>
            </div>
          </div>

          <div class="inset-section">
            <div class="inset-label">Производительность и батарея</div>
            <div class="inset-group">
              ${[
                { id: "AUTO", title: "Авто", sub: "Учитывает заряд батареи, CPU и активный плеер" },
                { id: "ECO", title: "Эко", sub: "Без размытия, снега и анимаций для минимума нагрузки GPU" },
                { id: "BALANCED", title: "Баланс", sub: "Облегчённый снег (30 FPS) и быстрый скролл" },
                { id: "ULTRA", title: "Ультра", sub: "Все визуальные эффекты и 60 FPS" }
              ].map((p) => `
                <button class="inset-row" data-set-perf="${p.id}">
                  <span class="row-text">
                    <span class="row-title">${p.title}</span>
                    <span class="row-sub">${p.sub}</span>
                  </span>
                  ${(state.perfProfile || "AUTO") === p.id ? `<span class="checkmark">✓</span>` : ""}
                </button>
              `).join("")}
            </div>
          </div>

          <div class="inset-section">
            <div class="inset-label">Цвет фона</div>
            <div class="inset-group">
              <div class="bg-swatch-row">
                ${BACKGROUNDS.map((b) => {
                  const sel = activeBgId === b.id;
                  const topCol = b.id === "default" ? activeThemeObj.surface : b.top;
                  const botCol = b.id === "default" ? activeThemeObj.canvas : b.canvas;
                  const lightSwatch = b.isLight === true || (b.id === "default" && activeThemeObj.isLight);
                  const iconColor = lightSwatch ? "#1A1418" : "#F6F2F5";
                  return `
                    <button class="bg-swatch-item" data-set-bg="${b.id}">
                      <span class="bg-swatch-box ${sel ? "selected" : ""}" style="background:linear-gradient(180deg, ${topCol}, ${botCol});color:${iconColor};">
                        ${sel ? "✓" : (b.id === "default" ? "✦" : "")}
                      </span>
                      <span style="font-size:11.5px;color:${sel ? "var(--mauve-text-primary)" : "var(--mauve-text-secondary)"};">${b.title}</span>
                    </button>
                  `;
                }).join("")}
              </div>
            </div>
          </div>

          <div class="inset-section">
            <div class="inset-label">Новые оформления</div>
            <div class="inset-group">${newThemes.map(renderThemeRow).join("")}</div>
          </div>

          <div class="inset-section">
            <div class="inset-label">Классические оформления</div>
            <div class="inset-group">${classicThemes.map(renderThemeRow).join("")}</div>
          </div>

          <div class="inset-section">
            <div class="inset-label">Новая палитра акцентов</div>
            <div class="inset-group">${renderAccentGrid(newAccents)}</div>
          </div>

          <div class="inset-section">
            <div class="inset-label">Классические акценты</div>
            <div class="inset-group">${renderAccentGrid(classicAccents)}</div>
          </div>
        </div>
      `;
    } else if (activeModal === "settings") {
      host.innerHTML = `
        <div class="modal-sheet">
          <div class="top-bar">
            <div>
              <div style="font-size:20px;font-weight:600;">Плеер и рекомендации</div>
              <div class="section-sub">Качество, озвучка и живой подбор</div>
            </div>
            <button class="btn-secondary" id="closeModalBtn">Готово</button>
          </div>

          <div class="inset-section">
            <div class="inset-label">Качество и озвучка по умолчанию</div>
            <div class="inset-group" style="padding:14px;display:flex;flex-direction:column;gap:14px;">
              <div>
                <div class="section-sub" style="margin-bottom:8px;">Качество видео</div>
                <div class="chip-row">
                  ${QUALITIES.map((q) => `
                    <button class="chip-btn ${(state.defaultQuality || "AUTO") === q.id ? "active" : ""}" data-def-quality="${q.id}">${q.label}</button>
                  `).join("")}
                </div>
              </div>

              <div style="border-top:1px solid var(--mauve-divider);padding-top:12px;">
                <div class="section-sub" style="margin-bottom:8px;">Озвучка / студия</div>
                <div class="chip-row">
                  ${AUDIO_PRESETS.map((a) => `
                    <button class="chip-btn ${(state.defaultAudioPreset || "AUTO") === a.id ? "active" : ""}" data-def-audio="${a.id}">${a.label}</button>
                  `).join("")}
                </div>
              </div>

              <div>
                <div class="section-sub" style="margin-bottom:6px;">Своя студия озвучки (необязательно)</div>
                <input class="auth-input" id="customVoiceoverInput" placeholder="Например: Пифагор, RHS, Jaskier, Субтитры" value="${esc(state.defaultCustomVoiceover || "")}" />
                <div class="section-sub" style="font-size:11.5px;margin-top:5px;">Применяется автоматически при запуске фильма, если дорожка есть в источниках.</div>
              </div>

              <div style="border-top:1px solid var(--mauve-divider);padding-top:12px;">
                <div class="section-sub" style="margin-bottom:8px;">Скорость воспроизведения</div>
                <div class="chip-row">
                  ${SPEEDS.map((sp) => `
                    <button class="chip-btn ${(state.defaultSpeed || "1.0") === sp ? "active" : ""}" data-def-speed="${sp}">${sp}×</button>
                  `).join("")}
                </div>
              </div>
            </div>
          </div>

          <div class="inset-section">
            <div class="inset-label">Живые рекомендации</div>
            <div class="inset-group">
              <button class="inset-row" data-settings-basis="WATCHED">
                <span class="row-text">
                  <span class="row-title">По истории просмотров</span>
                  <span class="row-sub">На основе фильмов и сериалов, которые вы уже посмотрели</span>
                </span>
                ${state.basis === "WATCHED" ? `<span class="checkmark">✓</span>` : ""}
              </button>
              <button class="inset-row" data-settings-basis="LIKED">
                <span class="row-text">
                  <span class="row-title">По лайкам и избранному</span>
                  <span class="row-sub">На основе фильмов с лайком и сохранённых в избранное</span>
                </span>
                ${state.basis === "LIKED" ? `<span class="checkmark">✓</span>` : ""}
              </button>
              <button class="inset-row" id="settingsRefreshRecsBtn">
                <span class="row-text">
                  <span class="row-title">${liveRecLoading ? "Обновляем подборку…" : "Обновить подборку сейчас"}</span>
                  <span class="row-sub">Загрузить свежие фильмы по вашим вкусам</span>
                </span>
                <span class="row-trailing">↻</span>
              </button>
            </div>
          </div>

          <div class="inset-section">
            <div class="inset-label">История</div>
            <div class="inset-group">
              <button class="inset-row" id="settingsClearHistoryBtn">
                <span class="row-text">
                  <span class="row-title">Очистить историю просмотра</span>
                  <span class="row-sub">Сбросить список недавно открытых фильмов</span>
                </span>
                <span class="row-trailing">›</span>
              </button>
            </div>
          </div>
        </div>
      `;
    } else if (activeModal === "ai") {
      host.innerHTML = `
        <div class="modal-sheet">
          <div class="top-bar">
            <div>
              <div style="font-size:20px;font-weight:600;">Подбор по описанию</div>
              <div class="section-sub">Настроение, жанр или похожий фильм</div>
            </div>
            <button class="btn-secondary" id="closeModalBtn">Закрыть</button>
          </div>
          <div class="inset-group">
            <button class="inset-row" data-ai-model="KINO_AI">
              <span class="row-text"><span class="row-title">KinoAI</span><span class="row-sub">Встроенная, без ключа</span></span>
              ${state.aiModel === "KINO_AI" ? `<span class="checkmark">✓</span>` : ""}
            </button>
            <button class="inset-row" data-ai-model="GEMINI">
              <span class="row-text"><span class="row-title">Gemini 2.5 Flash</span><span class="row-sub">Google LLM · по описанию</span></span>
              ${state.aiModel === "GEMINI" ? `<span class="checkmark">✓</span>` : ""}
            </button>
          </div>
          ${state.aiModel === "GEMINI" ? `
            <div class="search-box" style="max-width:none;">
              <input id="geminiKeyInput" type="password" placeholder="Gemini API Key (опционально)" value="${esc(state.geminiApiKey)}" />
            </div>
          ` : ""}
          <textarea id="aiPromptInput" class="textarea-input" placeholder="Например: мрачный детектив в дождливом городе или фантастика в духе Интерстеллара">${esc(aiPrompt)}</textarea>
          <button class="btn-primary full" id="aiSubmitBtn" ${aiLoading ? "disabled" : ""}>${aiLoading ? "Подбираем фильмы..." : "Подобрать"}</button>
          ${aiResult ? `
            <div class="card">
              <div style="font-size:12px;color:var(--mauve-accent);margin-bottom:4px;">${esc(aiResult.usedModelLabel)}</div>
              <div style="font-size:13px;">${esc(aiResult.summary)}</div>
            </div>
            <div class="inset-group" id="aiSwipeGroup">
              ${aiResult.recommendations.map((r) => renderSwipeRowHtml({
                rowKey: r.movie.kpId,
                leftAction: { action: "wishlist", icon: "+", label: "Желания", tone: "tone-primary" },
                rightActions: [
                  { action: "play", icon: "▶", label: "Смотреть", tone: "tone-play" },
                  { action: "wishlist", icon: "+", label: "Желания", tone: "tone-like" }
                ],
                foregroundHtml: `
                  <div class="inset-row" style="cursor:pointer;" data-play-id="${esc(r.movie.kpId)}">
                    <span class="row-left">
                      <img class="wishlist-thumb" src="${esc(r.movie.posterUrl)}" alt="" />
                      <span class="row-text">
                        <span class="row-title">${esc(r.movie.title)}</span>
                        <span class="row-sub">${r.matchPercent}% · ${esc(r.reason)}</span>
                      </span>
                    </span>
                    <span class="row-trailing">›</span>
                  </div>
                `
              })).join("")}
            </div>
          ` : ""}
        </div>
      `;
    } else if (activeModal === "import") {
      const count = parseTitlesFromRaw(importDraft).length;
      host.innerHTML = `
        <div class="modal-sheet">
          <div class="top-bar">
            <div>
              <div style="font-size:20px;font-weight:600;">Импорт списка</div>
              <div class="section-sub">Текст построчно, файл скриншота или Ctrl+V</div>
            </div>
            <button class="btn-secondary" id="closeModalBtn">Закрыть</button>
          </div>
          <label class="dropzone" for="ocrFileInput">
            ${ocrLoading ? "Распознаём скриншот..." : "Нажмите, чтобы выбрать скриншот, или вставьте его через Ctrl+V"}
          </label>
          <input id="ocrFileInput" type="file" accept="image/*" class="hidden" />
          ${ocrError ? `<div style="font-size:12.5px;color:var(--mauve-accent);">${esc(ocrError)}</div>` : ""}
          <textarea id="importDraftInput" class="textarea-input" placeholder="1. Интерстеллар&#10;2. Начало&#10;3. Бойцовский клуб">${esc(importDraft)}</textarea>
          ${count ? `<div class="section-sub">Распознано фильмов: ${count}</div>` : ""}
          <button class="btn-primary full" id="confirmImportBtn" ${count && !ocrLoading ? "" : "disabled"}>
            ${count ? `Добавить (${count}) и найти` : "Вставьте список или выберите скриншот"}
          </button>
        </div>
      `;
    } else if (activeModal === "account") {
      if (!authSession) {
        const ctaText = authBusy
          ? "Подключение…"
          : authTab === "register"
            ? "Создать аккаунт"
            : authTab === "reset"
              ? "Отправить письмо для сброса"
              : "Войти";
        host.innerHTML = `
          <div class="modal-sheet">
            <div class="top-bar">
              <div>
                <div style="font-size:20px;font-weight:600;">Аккаунт Mauve</div>
                <div class="section-sub">Синхронизация ПК и телефона через Firebase Spark</div>
              </div>
              <button class="btn-secondary" id="closeModalBtn">Закрыть</button>
            </div>

            <div class="segmented-control">
              <button class="segmented-btn ${authTab === "signin" ? "active" : ""}" data-auth-tab="signin">Вход</button>
              <button class="segmented-btn ${authTab === "register" ? "active" : ""}" data-auth-tab="register">Регистрация</button>
              <button class="segmented-btn ${authTab === "reset" ? "active" : ""}" data-auth-tab="reset">Восстановить</button>
            </div>

            <div class="inset-group">
              <div class="auth-form-card">
                ${authTab === "register" ? `
                  <input id="authNameInput" class="auth-input" type="text" placeholder="Имя" value="${esc(authForm.displayName)}" />
                ` : ""}
                <input id="authEmailInput" class="auth-input" type="email" placeholder="Email" value="${esc(authForm.email)}" />
                ${authTab !== "reset" ? `
                  <input id="authPassInput" class="auth-input" type="password" placeholder="${authTab === "register" ? "Пароль (от 6 символов)" : "Пароль"}" value="${esc(authForm.password)}" />
                ` : ""}
              </div>
            </div>

            ${authTab !== "reset" ? `
              <label class="remember-row">
                <span>
                  <div style="font-size:13.5px;font-weight:500;">Запомнить это устройство</div>
                  <div class="section-sub">${esc(deviceInfo.deviceName || "Этот ПК")} · вход сохранится после перезапуска</div>
                </span>
                <input id="authRememberCheckbox" type="checkbox" ${authForm.rememberDevice ? "checked" : ""} />
              </label>
            ` : ""}

            ${authError ? `<div class="auth-msg-error">${esc(authError)}</div>` : ""}
            ${authSuccess ? `<div class="auth-msg-ok">${esc(authSuccess)}</div>` : ""}

            <button class="btn-primary full" id="authSubmitBtn" ${authBusy ? "disabled" : ""}>${ctaText}</button>

            <div class="section-sub" style="line-height:1.45;">
              Используйте тот же email и пароль, что и на телефоне Android — избранное, просмотренное, оценки 1–10 и список желаний объединятся автоматически.
            </div>
          </div>
        `;
      } else {
        const displayName = (authSession.displayName || "").trim() || authSession.email.split("@")[0] || "Пользователь";
        const initials = displayName.split(/[\s._-]+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join("") || "M";
        const syncTitle = syncState.mode === "SYNCING"
          ? "Синхронизация…"
          : syncState.mode === "SYNCED"
            ? "Синхронизировано"
            : syncState.mode === "OFFLINE_PENDING"
              ? "Офлайн · изменения в очереди"
              : "Готово к синхронизации";
        const syncSub = syncState.error
          ? syncState.error
          : syncState.lastSyncedAtMs
            ? `Обновлено в ${new Date(syncState.lastSyncedAtMs).toLocaleTimeString("ru-RU", { hour: "2-digit", minute: "2-digit" })} · Firebase Spark`
            : "Cloud Firestore · общая база с Android";
        const ratingsCount = Object.keys(state.userRatings || {}).length;

        host.innerHTML = `
          <div class="modal-sheet">
            <div class="top-bar">
              <div>
                <div style="font-size:20px;font-weight:600;">Профиль Mauve</div>
                <div class="section-sub">Синхронизация между ПК и телефоном</div>
              </div>
              <button class="btn-secondary" id="closeModalBtn">Закрыть</button>
            </div>

            <div class="inset-group">
              <div class="account-profile-header">
                <div class="account-avatar-lg">${esc(initials)}</div>
                <div style="min-width:0;flex:1;">
                  <div style="font-size:16px;font-weight:600;">${esc(displayName)}</div>
                  <div class="section-sub">${esc(authSession.email)}</div>
                </div>
              </div>
              <div class="account-metrics-row">
                <div><div class="account-metric-val">${state.favorites.length}</div><div class="account-metric-lbl">Избранное</div></div>
                <div><div class="account-metric-val">${state.watched.length}</div><div class="account-metric-lbl">Просмотр.</div></div>
                <div><div class="account-metric-val">${ratingsCount}</div><div class="account-metric-lbl">Оценок</div></div>
                <div><div class="account-metric-val">${state.wishlist.length}</div><div class="account-metric-lbl">Желания</div></div>
              </div>
            </div>

            <div class="inset-section">
              <div class="inset-label">Облачная синхронизация</div>
              <div class="inset-group">
                <div class="inset-row">
                  <span class="row-text">
                    <span class="row-title">${esc(syncTitle)}</span>
                    <span class="row-sub">${esc(syncSub)}</span>
                  </span>
                  <span class="row-trailing" style="color:var(--mauve-accent);">${syncState.mode === "SYNCED" ? "✓" : "↻"}</span>
                </div>
                <div style="padding:12px 14px;">
                  <button class="btn-secondary full" id="authSyncNowBtn" ${syncState.mode === "SYNCING" ? "disabled" : ""}>
                    ${syncState.mode === "SYNCING" ? "Синхронизация…" : "↻ Синхронизировать сейчас"}
                  </button>
                </div>
              </div>
            </div>

            ${authEditingName ? `
              <div class="inset-group">
                <div class="auth-form-card">
                  <input id="authEditNameInput" class="auth-input" type="text" placeholder="Новое имя профиля" value="${esc(displayName)}" />
                  <div style="display:flex;gap:8px;">
                    <button class="btn-secondary" id="authCancelEditNameBtn" style="flex:1;">Отмена</button>
                    <button class="btn-primary" id="authSaveEditNameBtn" style="flex:1;" ${authBusy ? "disabled" : ""}>Сохранить</button>
                  </div>
                </div>
              </div>
            ` : ""}

            ${authError ? `<div class="auth-msg-error">${esc(authError)}</div>` : ""}
            ${authSuccess ? `<div class="auth-msg-ok">${esc(authSuccess)}</div>` : ""}

            <div class="inset-section">
              <div class="inset-label">Управление аккаунтом</div>
              <div class="inset-group">
                <button class="inset-row" id="authToggleRememberBtn">
                  <span class="row-text">
                    <span class="row-title">Это устройство: ${esc(deviceInfo.deviceName || "Windows ПК")}</span>
                    <span class="row-sub">${deviceInfo.rememberDevice ? "Запомнено · автоматический вход включён" : "Не запомнено · потребуется повторный вход"}</span>
                  </span>
                  <span class="row-trailing" style="color:${deviceInfo.rememberDevice ? "var(--mauve-accent)" : "var(--mauve-text-muted)"};">${deviceInfo.rememberDevice ? "Вкл" : "Выкл"}</span>
                </button>
                <button class="inset-row" id="authToggleEditNameBtn">
                  <span class="row-text"><span class="row-title">Изменить имя профиля</span></span>
                  <span class="row-trailing">›</span>
                </button>
                <button class="inset-row" id="authSwitchAccountBtn">
                  <span class="row-text">
                    <span class="row-title">Сменить аккаунт</span>
                    <span class="row-sub">Выйти и войти под другим email</span>
                  </span>
                  <span class="row-trailing">›</span>
                </button>
                <button class="inset-row" id="authSignOutBtn">
                  <span class="row-text">
                    <span class="row-title" style="color:#D48A9A;">Выйти из аккаунта</span>
                    <span class="row-sub">Вернуться в локальный офлайн-режим</span>
                  </span>
                  <span class="row-trailing">›</span>
                </button>
              </div>
            </div>
          </div>
        `;
      }
    } else if (activeModal === "updates") {
      const st = updateState;
      const cfg = st.config || {};
      const rel = st.release;
      const pct = Math.round((Number(st.downloadProgress) || 0) * 100);
      const sources = [
        { id: "AUTO", title: "Авто", sub: "GitHub Releases → Firebase → JSON" },
        { id: "GITHUB", title: "GitHub Releases", sub: "Релизы aga28307-cmyk/mauve" },
        { id: "FIREBASE", title: "Firebase Firestore", sub: "Документ app_config/updates" },
        { id: "CUSTOM_JSON", title: "Свой URL", sub: "Прямая ссылка на update.json" }
      ];
      let statusBody = "";
      if (st.status === "CHECKING") {
        statusBody = `<div class="row-sub">Проверяем наличие новых версий…</div>`;
      } else if (st.status === "UP_TO_DATE") {
        statusBody = `
          <div class="row-title" style="color:var(--mauve-accent);">✓ Установлена актуальная версия</div>
          <div class="row-sub">${esc(st.statusHint || "Новых обновлений пока нет")}</div>
        `;
      } else if ((st.status === "AVAILABLE" || st.status === "DOWNLOADING" || st.status === "READY_TO_INSTALL") && rel) {
        const meta = [rel.sourceLabel, rel.publishedAt, rel.fileSizeBytes > 0 ? formatBytesMb(rel.fileSizeBytes) : ""].filter(Boolean).join(" · ");
        statusBody = `
          <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;">
            <div>
              <div class="row-title" style="font-size:16px;">Mauve v${esc(rel.versionName)}</div>
              ${meta ? `<div class="row-sub">${esc(meta)}</div>` : ""}
            </div>
            ${rel.isMandatory ? `<span style="color:var(--mauve-accent);font-size:12px;font-weight:600;">Важное</span>` : ""}
          </div>
          ${rel.releaseNotes ? `<div class="update-notes">${esc(rel.releaseNotes)}</div>` : ""}
          ${st.status === "DOWNLOADING" ? `
            <div style="display:flex;flex-direction:column;gap:6px;margin-top:4px;">
              <div class="update-progress-track"><div class="update-progress-fill" style="width:${st.totalBytes > 0 ? pct : 35}%;"></div></div>
              <div class="row-sub">${st.totalBytes > 0 ? `Скачивание: ${pct}% (${formatBytesMb(st.downloadedBytes)} / ${formatBytesMb(st.totalBytes)})` : `Скачивание: ${formatBytesMb(st.downloadedBytes)}`}</div>
            </div>
          ` : ""}
          ${st.statusHint ? `<div class="row-sub" style="color:var(--mauve-accent);">${esc(st.statusHint)}</div>` : ""}
        `;
      } else if (st.status === "ERROR") {
        statusBody = `<div class="row-sub" style="color:#D48A9A;">${esc(st.errorMessage || "Не удалось проверить обновления")}</div>`;
      } else {
        statusBody = `<div class="row-sub">${esc(st.statusHint || "Нажмите «Проверить обновления», чтобы узнать о новых версиях.")}</div>`;
      }

      let actionButtons = "";
      if (st.status === "DOWNLOADING") {
        actionButtons = `<button class="btn-secondary" id="updCancelBtn" style="width:100%;">Отменить загрузку</button>`;
      } else if (st.status === "READY_TO_INSTALL") {
        actionButtons = `<button class="btn-primary" id="updInstallBtn" style="width:100%;">Запустить установщик v${esc(rel?.versionName || "")}</button>`;
      } else if (st.status === "AVAILABLE" && rel?.downloadUrl) {
        actionButtons = rel.isDirectInstaller
          ? `
            <button class="btn-primary" id="updDownloadBtn" style="width:100%;">Скачать и установить v${esc(rel.versionName)}</button>
            <button class="btn-secondary" id="updBrowserBtn" style="width:100%;">Открыть в браузере</button>
          `
          : `<button class="btn-primary" id="updBrowserBtn" style="width:100%;">Открыть страницу загрузки</button>`;
      } else {
        actionButtons = `<button class="btn-primary" id="updCheckNowBtn" style="width:100%;" ${st.status === "CHECKING" ? "disabled" : ""}>${st.status === "CHECKING" ? "Проверка…" : "Проверить обновления"}</button>`;
      }

      host.innerHTML = `
        <div class="modal-sheet">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <div>
              <div style="font-size:22px;font-weight:600;">Обновления Mauve</div>
              <div class="row-sub">Текущая версия: v${esc(st.currentVersion)} (Windows)</div>
            </div>
            <button class="btn-secondary" style="height:34px;padding:0 12px;" data-close-modal>Закрыть</button>
          </div>

          <div class="inset-section">
            <div class="inset-label">Статус</div>
            <div class="inset-group" style="padding:16px;display:flex;flex-direction:column;gap:12px;">
              ${statusBody}
              <div style="display:flex;flex-direction:column;gap:8px;margin-top:2px;">
                ${actionButtons}
              </div>
            </div>
          </div>

          <div class="inset-section">
            <div class="inset-label">Параметры проверки</div>
            <div class="inset-group">
              <button class="inset-row" id="updToggleAutoCheckBtn">
                <span class="row-text">
                  <span class="row-title">Проверять при запуске</span>
                  <span class="row-sub">Тихая проверка новых версий при открытии</span>
                </span>
                <span class="row-trailing" style="color:${cfg.autoCheckOnLaunch ? "var(--mauve-accent)" : "var(--mauve-text-muted)"};">${cfg.autoCheckOnLaunch ? "Вкл" : "Выкл"}</span>
              </button>
              <button class="inset-row" id="updToggleSettingsBtn">
                <span class="row-text">
                  <span class="row-title">Источник обновлений</span>
                  <span class="row-sub">${esc(sources.find((s) => s.id === cfg.sourceType)?.title || "Авто")}</span>
                </span>
                <span class="row-trailing">${updateShowSettings ? "Скрыть" : "Настроить"}</span>
              </button>
            </div>
          </div>

          ${updateShowSettings ? `
            <div class="inset-section">
              <div class="inset-label">Режим источника</div>
              <div class="inset-group">
                ${sources.map((s) => `
                  <button class="inset-row" data-upd-source="${s.id}">
                    <span class="row-text">
                      <span class="row-title">${s.title}</span>
                      <span class="row-sub">${s.sub}</span>
                    </span>
                    ${cfg.sourceType === s.id ? `<span class="checkmark">✓</span>` : ""}
                  </button>
                `).join("")}
              </div>
            </div>

            <div class="inset-section">
              <div class="inset-label">GitHub и JSON-манифест</div>
              <div class="inset-group" style="padding:14px;display:flex;flex-direction:column;gap:10px;">
                <input class="text-input" id="updGithubRepoInput" placeholder="GitHub репозиторий (например: alex/mauve-cinema)" value="${esc(updateForm.githubRepo)}" />
                <input class="text-input" id="updCustomUrlInput" placeholder="URL на update.json (опционально)" value="${esc(updateForm.customManifestUrl)}" />
                <button class="btn-secondary" id="updSaveConfigBtn" style="width:100%;">Сохранить и проверить</button>
                <div class="row-sub" style="font-size:11.5px;">Firebase работает автоматически: создайте документ app_config/updates в Firestore Console.</div>
              </div>
            </div>
          ` : ""}
        </div>
      `;
    }
    bindModalEvents();
  }

  function renderMiniPlayer() {
    const el = document.getElementById("miniPlayer");
    if (!state.miniPlayerVisible || !state.activePlayerMovie || state.activeTab === "player") {
      el.classList.add("hidden");
      return;
    }
    const m = state.activePlayerMovie;
    el.classList.remove("hidden");
    el.innerHTML = `
      <img class="wishlist-thumb" src="${esc(m.posterUrl)}" alt="" />
      <div class="row-text" style="flex:1;">
        <div class="row-title">${esc(m.title)}</div>
        <div class="row-sub">Нажмите, чтобы развернуть</div>
      </div>
      <button class="btn-primary" style="height:32px;padding:0 12px;font-size:12px;" id="miniResumeBtn">▶</button>
      <button style="color:var(--mauve-text-muted);padding:4px 6px;" id="miniCloseBtn">✕</button>
    `;
    el.onclick = () => {
      state.activeTab = "player";
      state.miniPlayerVisible = false;
      render();
    };
    el.querySelector("#miniCloseBtn").onclick = (e) => {
      e.stopPropagation();
      destroyParkedPlayerIframe();
      state.miniPlayerVisible = false;
      state.activePlayerMovie = null;
      render();
    };
  }

  function updateSidebar() {
    document.getElementById("sidebarStats").textContent = `${state.watched.length} просмотрено · ${state.liked.length} лайков`;
    document.getElementById("badgeWishlist").textContent = state.wishlist.filter((w) => !w.completed).length;
    document.getElementById("badgeWatched").textContent = state.watched.length;
    document.getElementById("badgeFavorites").textContent = state.favorites.length;
    const dlBadge = document.getElementById("badgeDownloads");
    if (dlBadge) {
      const doneCnt = offlineDownloads.filter((d) => d.status === "completed").length;
      const activeCnt = offlineDownloads.filter((d) => d.status === "downloading").length;
      dlBadge.textContent = activeCnt > 0 ? `${doneCnt}+${activeCnt}` : String(doneCnt);
    }
    document.getElementById("sidebarAiModel").textContent = state.aiModel === "GEMINI" ? "Gemini 2.5 Flash" : "KinoAI";
    const t = THEMES.find((x) => x.id === state.theme)?.title || "Mauve";
    const bg = BACKGROUNDS.find((x) => x.id === (state.background || "default"));
    const a = ACCENTS.find((x) => x.id === state.accent)?.title || "Mauve";
    const themeSub = bg && bg.id !== "default" ? `${t} · ${bg.title}` : `${t} · ${a}`;
    const themeEl = document.getElementById("sidebarThemeLabel");
    if (themeEl) themeEl.textContent = themeSub;

    const qObj = QUALITIES.find((q) => q.id === (state.defaultQuality || "AUTO"));
    const aObj = AUDIO_PRESETS.find((x) => x.id === (state.defaultAudioPreset || "AUTO"));
    const voiceLabel = (state.defaultCustomVoiceover || "").trim() || aObj?.label || "Авто";
    const playerEl = document.getElementById("sidebarPlayerLabel");
    if (playerEl) playerEl.textContent = `${qObj?.shortLabel || "Авто"} · ${voiceLabel}`;

    const updSub = document.getElementById("sidebarUpdateSub");
    const updBadge = document.getElementById("sidebarUpdateBadge");
    if (updSub && updBadge) {
      const rel = updateState.release;
      const hasNew = rel && (updateState.status === "AVAILABLE" || updateState.status === "DOWNLOADING" || updateState.status === "READY_TO_INSTALL");
      if (updateState.status === "DOWNLOADING") {
        updSub.textContent = `Скачивание ${Math.round((updateState.downloadProgress || 0) * 100)}%`;
        updBadge.textContent = "…";
        updBadge.style.color = "var(--mauve-accent)";
      } else if (updateState.status === "READY_TO_INSTALL" && rel) {
        updSub.textContent = `Готово · v${rel.versionName}`;
        updBadge.textContent = "Обновить";
        updBadge.style.color = "var(--mauve-accent)";
      } else if (hasNew) {
        updSub.textContent = `Доступна v${rel.versionName}`;
        updBadge.textContent = "Новое";
        updBadge.style.color = "var(--mauve-accent)";
      } else if (updateState.status === "UP_TO_DATE") {
        updSub.textContent = `Актуальная · v${updateState.currentVersion}`;
        updBadge.textContent = "✓";
        updBadge.style.color = "";
      } else {
        updSub.textContent = `Текущая · v${updateState.currentVersion}`;
        updBadge.textContent = "›";
        updBadge.style.color = "";
      }
    }

    const accTitle = document.getElementById("sidebarAccountTitle");
    const accSub = document.getElementById("sidebarAccountSub");
    const accAvatar = document.getElementById("sidebarAccountAvatar");
    const accBadge = document.getElementById("sidebarAccountBadge");
    if (accTitle && accSub && accAvatar && accBadge) {
      if (authSession) {
        const name = (authSession.displayName || "").trim() || authSession.email.split("@")[0] || "Профиль";
        const initials = name.split(/[\s._-]+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join("") || "M";
        accAvatar.textContent = initials;
        accTitle.textContent = name;
        accSub.textContent =
          syncState.mode === "SYNCING" ? "Синхронизация…" :
          syncState.mode === "SYNCED" ? `${authSession.email} · В облаке` :
          syncState.mode === "OFFLINE_PENDING" ? "Офлайн · ожидает сеть" :
          authSession.email;
        accBadge.textContent = syncState.mode === "SYNCED" ? "✓" : "›";
      } else {
        accAvatar.textContent = "◎";
        accTitle.textContent = "Войти в Mauve";
        accSub.textContent = "Локальный режим · Синхронизация";
        accBadge.textContent = "›";
      }
    }

    document.querySelectorAll("[data-nav]").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.nav === state.activeTab);
    });
  }

  function bindMainEvents() {
    const main = document.getElementById("mainContainer");

    main.querySelectorAll("[data-play-id]").forEach((el) => {
      el.addEventListener("click", (e) => {
        if (e.target.closest("[data-wl-toggle]")) return;
        const m = findMovieAny(el.dataset.playId);
        if (m) openMovieDetail(m);
      });
    });

    main.querySelectorAll("[data-detail-id]").forEach((el) => {
      el.addEventListener("click", () => {
        const m = findMovieAny(el.dataset.detailId);
        if (m) openMovieDetail(m);
      });
    });

    // Movie Detail Screen actions
    main.querySelector("#detailBackBtn")?.addEventListener("click", () => {
      state.activeTab = state.previousTab || "catalog";
      render();
    });
    main.querySelector("#detailWatchBtn")?.addEventListener("click", () => {
      activeOfflinePlaybackItem = null;
      if (state.detailMovie) openMovie(state.detailMovie);
    });
    main.querySelector("#detailOfflinePlayBtn")?.addEventListener("click", () => {
      if (!state.detailMovie) return;
      const dl = findDownloadForKpId(state.detailMovie.kpId);
      if (dl?.status === "completed") playOfflineDownloadPc(dl);
    });
    main.querySelector("#detailDownloadBtn")?.addEventListener("click", () => {
      if (!state.detailMovie) return;
      const dl = findDownloadForKpId(state.detailMovie.kpId);
      if (dl?.status === "downloading") {
        cancelPcDownload(dl.id);
        return;
      }
      const qRaw = prompt("Выберите качество MP4 для офлайн-скачивания (360, 480, 720 или 1080):", "720");
      if (qRaw === null) return;
      const q = [360, 480, 720, 1080].includes(Number(qRaw.trim())) ? Number(qRaw.trim()) : 720;
      startPcDownload(state.detailMovie, q);
    });
    main.querySelector("#refreshDownloadsBtn")?.addEventListener("click", () => fetchPcDownloads(false));
    main.querySelectorAll("[data-dl-play]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const item = offlineDownloads.find((d) => d.id === btn.dataset.dlPlay);
        if (item) playOfflineDownloadPc(item);
      });
    });
    main.querySelectorAll("[data-dl-cancel]").forEach((btn) => {
      btn.addEventListener("click", () => cancelPcDownload(btn.dataset.dlCancel));
    });
    main.querySelectorAll("[data-dl-del]").forEach((btn) => {
      btn.addEventListener("click", () => deletePcDownload(btn.dataset.dlDel));
    });
    main.querySelector("#detailTrailerBtn")?.addEventListener("click", () => {
      if (!state.detailMovie) return;
      const q = encodeURIComponent(`${state.detailMovie.title} ${state.detailMovie.year || ""} официальный трейлер`);
      window.open(`https://www.youtube.com/results?search_query=${q}`, "_blank", "noopener");
    });
    main.querySelector("#detailCollectionBtn")?.addEventListener("click", () => {
      if (state.detailMovie) promptAddToCollectionPc(state.detailMovie.kpId);
    });
    main.querySelector("#createCollectionBtn")?.addEventListener("click", () => {
      promptCreateCollectionPc(null);
    });
    main.querySelector("#deleteActiveCollectionBtn")?.addEventListener("click", () => {
      if (!activeCollectionFilterId) return;
      state.collections = (state.collections || []).filter((c) => c.id !== activeCollectionFilterId);
      activeCollectionFilterId = "";
      saveState();
      render();
    });
    main.querySelectorAll("[data-col-filter]").forEach((btn) => {
      btn.addEventListener("click", () => {
        activeCollectionFilterId = btn.dataset.colFilter || "";
        render();
      });
    });
    main.querySelector("#detailWishlistBtn")?.addEventListener("click", () => toggleMovieInWishlist(state.detailMovie));
    main.querySelector("#detailWatchedBtn")?.addEventListener("click", () => toggleInList("watched", state.detailMovie));
    main.querySelector("#detailLikeBtn")?.addEventListener("click", () => toggleInList("liked", state.detailMovie));
    main.querySelector("#detailFavBtn")?.addEventListener("click", () => toggleInList("favorites", state.detailMovie));
    main.querySelectorAll("[data-rate-score]").forEach((b) => {
      b.addEventListener("click", () => {
        if (!state.detailMovie) return;
        const score = Number(b.dataset.rateScore);
        const cur = state.userRatings?.[state.detailMovie.kpId];
        setUserRating(state.detailMovie, cur === score ? null : score);
      });
    });
    main.querySelector("#detailClearRatingBtn")?.addEventListener("click", () => {
      if (state.detailMovie) setUserRating(state.detailMovie, null);
    });
    main.querySelector("#detailShareBtn")?.addEventListener("click", () => {
      if (!state.detailMovie) return;
      const seg = state.detailMovie.mediaType === "SERIES" ? "series" : "film";
      const link = `https://www.kinopoisk.ru/${seg}/${state.detailMovie.kpId}/`;
      navigator.clipboard?.writeText(`${state.detailMovie.title} — ${link}`).catch(() => {});
      shareCopiedKpId = state.detailMovie.kpId;
      render();
      setTimeout(() => {
        if (shareCopiedKpId === state.detailMovie?.kpId) {
          shareCopiedKpId = null;
          if (state.activeTab === "detail") render();
        }
      }, 1500);
    });
    main.querySelector("#detailAiMatchBtn")?.addEventListener("click", () => {
      if (!state.detailMovie) return;
      aiPrompt = `Фильмы похожие на «${state.detailMovie.title}»`;
      activeModal = "ai";
      renderModal();
    });

    // Series Tracker SxxExx (#23) & Timecode Notes (#24) listeners
    if (state.detailMovie) {
      const dKpId = state.detailMovie.kpId;
      main.querySelectorAll("[data-ep-toggle]").forEach((btn) => {
        btn.addEventListener("click", () => {
          const [s, e] = btn.dataset.epToggle.split(":").map(Number);
          toggleSeriesEpisodePc(dKpId, s, e);
        });
      });
      main.querySelectorAll("[data-ep-season]").forEach((btn) => {
        btn.addEventListener("click", () => selectSeriesSeasonPc(dKpId, Number(btn.dataset.epSeason)));
      });
      main.querySelector("#seriesMarkNextBtn")?.addEventListener("click", () => markNextSeriesEpisodePc(dKpId));
      main.querySelector("#seriesAddSeasonBtn")?.addEventListener("click", () => addSeriesSeasonPc(dKpId));
      main.querySelector("#seriesAddEpSlotBtn")?.addEventListener("click", () => addSeriesEpisodeSlotPc(dKpId));
      main.querySelector("#detailAddNoteBtn")?.addEventListener("click", () => promptAddTimecodeNotePc(dKpId));
      main.querySelectorAll("[data-note-del]").forEach((btn) => {
        btn.addEventListener("click", () => deleteTimecodeNotePc(dKpId, btn.dataset.noteDel));
      });
      main.querySelectorAll("[data-note-reveal]").forEach((btn) => {
        btn.addEventListener("click", () => {
          const id = btn.dataset.noteReveal;
          if (revealedSpoilerNoteIds.has(id)) revealedSpoilerNoteIds.delete(id);
          else revealedSpoilerNoteIds.add(id);
          render();
        });
      });
      main.querySelectorAll("[data-note-jump]").forEach((btn) => {
        btn.addEventListener("click", () => {
          const sec = Number(btn.dataset.noteJump) || 0;
          if (state.detailMovie) {
            state.progressMap[dKpId] = {
              kpId: dKpId,
              positionSeconds: sec,
              durationSeconds: state.progressMap[dKpId]?.durationSeconds || 0,
              updatedAtEpochMs: Date.now()
            };
            saveState();
            openMovie(state.detailMovie);
          }
        });
      });
    }

    const searchInput = main.querySelector("#catalogSearchInput");
    if (searchInput) {
      searchInput.addEventListener("input", (e) => {
        state.searchQuery = e.target.value;
        clearTimeout(searchTimer);
        if (state.searchQuery.trim().length >= 2) {
          isSearchingOnline = true;
          searchTimer = setTimeout(async () => {
            try {
              const r = await fetch(`/api/search?q=${encodeURIComponent(state.searchQuery.trim())}`);
              const d = await r.json();
              onlineResults = d.items || [];
            } catch {
              onlineResults = [];
            } finally {
              isSearchingOnline = false;
              render(true);
            }
          }, 300);
        } else {
          onlineResults = [];
          isSearchingOnline = false;
        }
        render(true);
      });
    }

    main.querySelector("#clearSearchBtn")?.addEventListener("click", () => {
      state.searchQuery = "";
      onlineResults = [];
      render();
    });

    main.querySelector("#catalogAiRow")?.addEventListener("click", () => {
      activeModal = "ai";
      renderModal();
    });

    main.querySelector("#spotWatchNowBtn")?.addEventListener("click", () => {
      const list = getSpotlightMovies();
      const target = list[state.spotlightIndex % list.length]?.movie;
      if (target) openMovie(target);
    });

    main.querySelector("#spotFavBtn")?.addEventListener("click", () => {
      const list = getSpotlightMovies();
      const target = list[state.spotlightIndex % list.length]?.movie;
      if (target) toggleInList("favorites", target);
    });

    main.querySelectorAll("[data-starter-like]").forEach((btn) => {
      btn.addEventListener("click", (e) => {
        e.stopPropagation();
        const m = findMovieAny(btn.dataset.starterLike);
        if (m) toggleInList("liked", m);
      });
    });

    main.querySelectorAll("[data-spot-idx]").forEach((b) => {
      b.addEventListener("click", () => {
        state.spotlightIndex = Number(b.dataset.spotIdx);
        render();
      });
    });

    main.querySelectorAll("[data-basis]").forEach((b) => {
      b.addEventListener("click", () => {
        state.basis = b.dataset.basis;
        saveState();
        render();
        scheduleLiveRecommendationsRefresh(false);
      });
    });

    main.querySelector("#refreshRecsBtn")?.addEventListener("click", () => {
      scheduleLiveRecommendationsRefresh(true);
    });

    main.querySelectorAll("[data-filter]").forEach((b) => {
      b.addEventListener("click", () => {
        state.filter = b.dataset.filter;
        render();
      });
    });

    // Wishlist events + Telegram swipe actions
    main.querySelector("#wlImportTextBtn")?.addEventListener("click", () => { activeModal = "import"; renderModal(); });
    main.querySelector("#wlImportShotBtn")?.addEventListener("click", () => { activeModal = "import"; renderModal(); });
    main.querySelector("#wlRouletteBtn")?.addEventListener("click", () => {
      rouletteSkipped = new Set();
      roulettePick = pickRouletteMovie();
      activeModal = "roulette";
      renderModal();
    });
    main.querySelector("#openWrappedBtn")?.addEventListener("click", () => {
      activeModal = "wrapped";
      renderModal();
    });
    const wlQuick = main.querySelector("#wlQuickInput");
    main.querySelector("#wlQuickAddBtn")?.addEventListener("click", () => {
      if (wlQuick?.value.trim()) importRawText(wlQuick.value.trim());
    });
    wlQuick?.addEventListener("keydown", (e) => {
      if (e.key === "Enter" && wlQuick.value.trim()) importRawText(wlQuick.value.trim());
    });
    main.querySelectorAll("[data-wl-filter]").forEach((b) => {
      b.addEventListener("click", () => { state.wishlistFilter = b.dataset.wlFilter; render(); });
    });
    main.querySelectorAll("[data-wl-toggle]").forEach((b) => {
      b.addEventListener("click", (e) => {
        e.stopPropagation();
        toggleWishlistItemDone(b.dataset.wlToggle);
      });
    });
    main.querySelectorAll("[data-wl-retry]").forEach((b) => {
      b.addEventListener("click", () => {
        const item = state.wishlist.find((w) => w.id === b.dataset.wlRetry);
        if (!item) return;
        state.wishlist = state.wishlist.map((w) => w.id === item.id ? { ...w, searching: true } : w);
        render();
        resolveWishlistItem(item);
      });
    });

    const wlGroup = main.querySelector("#wishlistSwipeGroup");
    if (wlGroup) {
      attachTelegramSwipeHandlers(wlGroup, (action, itemId) => {
        const item = state.wishlist.find((w) => w.id === itemId);
        if (!item) return;
        if (action === "toggle_done") toggleWishlistItemDone(itemId);
        else if (action === "play" && item.movie) openMovie(item.movie);
        else if (action === "retry") {
          state.wishlist = state.wishlist.map((w) => w.id === itemId ? { ...w, searching: true } : w);
          render();
          resolveWishlistItem(item);
        } else if (action === "like" && item.movie) toggleInList("liked", item.movie);
        else if (action === "delete") {
          state.wishlist = state.wishlist.filter((w) => w.id !== itemId);
          markWishlistMutated(itemId, true);
          saveState();
          render();
        }
      });
    }

    // Watched view switcher + Telegram swipe actions
    main.querySelectorAll("[data-watched-view]").forEach((b) => {
      b.addEventListener("click", () => {
        state.watchedView = b.dataset.watchedView;
        saveState();
        render();
      });
    });

    const watchedGroup = main.querySelector("#watchedSwipeGroup");
    if (watchedGroup) {
      attachTelegramSwipeHandlers(watchedGroup, (action, kpId) => {
        const m = state.watched.find((x) => x.kpId === kpId);
        if (!m) return;
        if (action === "like") toggleInList("liked", m);
        else if (action === "play") openMovie(m);
        else if (action === "wishlist") toggleMovieInWishlist(m);
        else if (action === "remove_watched") {
          state.watched = state.watched.filter((x) => x.kpId !== kpId);
          markMovieMutated(kpId);
          saveState();
          render();
        }
      });
    }

    // Player events
    main.querySelector("#playerMinimizeBtn")?.addEventListener("click", minimizePlayer);
    main.querySelector("#retryStreamsBtn")?.addEventListener("click", () => loadStreamsForMovie(state.activePlayerMovie, true));
    main.querySelectorAll("[data-stream-id]").forEach((b) => {
      b.addEventListener("click", () => {
        activeStreamId = b.dataset.streamId;
        render();
      });
    });
    main.querySelector("#playerFullscreenBtn")?.addEventListener("click", () => {
      const wrap = main.querySelector(".player-frame-wrap");
      wrap?.requestFullscreen?.();
    });
    main.querySelector("#playerLikeBtn")?.addEventListener("click", () => toggleInList("liked", state.activePlayerMovie));
    main.querySelector("#playerWatchedBtn")?.addEventListener("click", () => toggleInList("watched", state.activePlayerMovie));
    main.querySelector("#playerWishlistBtn")?.addEventListener("click", () => toggleMovieInWishlist(state.activePlayerMovie));
    main.querySelector("#playerFavBtn")?.addEventListener("click", () => toggleInList("favorites", state.activePlayerMovie));
    main.querySelector("#playerAddNoteBtn")?.addEventListener("click", () => {
      if (state.activePlayerMovie) promptAddTimecodeNotePc(state.activePlayerMovie.kpId);
    });
    main.querySelector("#playerReloadBtn")?.addEventListener("click", () => loadStreamsForMovie(state.activePlayerMovie, true));
    main.querySelector("#playerSourceModeToggleBtn")?.addEventListener("click", () => {
      const wasManual = state.sourceMode === "manual";
      state.sourceMode = wasManual ? "auto" : "manual";
      saveState();
      if (state.sourceMode === "auto" && playerStreams.length) {
        const best = pickPreferredStream(playerStreams);
        if (best) activeStreamId = best.id;
      }
      render(true);
    });
    main.querySelectorAll("[data-stream-id]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const picked = playerStreams.find((s) => s.id === btn.dataset.streamId);
        if (!picked) return;
        state.sourceMode = "manual";
        state.manualSourceType = picked.type || "";
        saveState();
        activeStreamId = picked.id;
        render(true);
      });
    });
    // Auto-fallback if native HTML5 <video> errors in Auto mode
    main.querySelector("#playerVideo")?.addEventListener("error", () => {
      if (activeOfflinePlaybackItem) return;
      if ((state.sourceMode || "auto") !== "manual" && playerStreams.length > 1) {
        const curIdx = playerStreams.findIndex((s) => s.id === activeStreamId);
        const next = playerStreams.find((s, i) => i !== curIdx && s.healthy) || playerStreams[(curIdx + 1) % playerStreams.length];
        if (next && next.id !== activeStreamId) {
          activeStreamId = next.id;
          render(true);
        }
      }
    });
    main.querySelector("#playerNextStreamBtn")?.addEventListener("click", () => {
      if (playerStreams.length < 2) return;
      const idx = playerStreams.findIndex((s) => s.id === activeStreamId);
      const next = playerStreams[(idx + 1) % playerStreams.length];
      if (next) {
        state.sourceMode = "manual";
        state.manualSourceType = next.type || "";
        saveState();
        activeStreamId = next.id;
        render(true);
      }
    });
    main.querySelector("#playerPinTopBtn")?.addEventListener("click", () => {
      isAlwaysOnTop = !isAlwaysOnTop;
      try {
        window.chrome?.webview?.postMessage(`alwaysOnTop:${isAlwaysOnTop ? "on" : "off"}`);
      } catch { /* browser mode */ }
      render();
    });
    main.querySelector("#playerExternalBtn")?.addEventListener("click", async () => {
      const active = playerStreams.find((s) => s.id === activeStreamId) || playerStreams[0];
      if (!active?.directUrl) return;
      try {
        const r = await fetch("/api/player/external", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ url: active.directUrl, title: state.activePlayerMovie?.title || "Mauve" })
        });
        const data = await r.json().catch(() => ({}));
        if (!r.ok) {
          alert(data.error || "Не удалось запустить внешний плеер");
        }
      } catch {
        alert("Не удалось связаться с локальным сервером Mauve");
      }
    });
  }

  function bindModalEvents() {
    const host = document.getElementById("modalHost");
    host.onclick = (e) => {
      if (e.target === host && activeModal !== "onboarding") {
        activeModal = null;
        renderModal();
      }
    };
    host.querySelector("#closeModalBtn")?.addEventListener("click", () => {
      activeModal = null;
      renderModal();
    });
    host.querySelector("#handoffCopyBtn")?.addEventListener("click", () => {
      const info = handoffInfoCache;
      if (!info) return;
      const ip = info.ips?.[0] || "127.0.0.1";
      const text = `${ip}:${info.port || 4177} · PIN: ${info.pin}`;
      navigator.clipboard?.writeText(text).catch(() => {});
      alert(`Скопировано: ${text}`);
    });
    host.querySelector("#handoffRotatePinBtn")?.addEventListener("click", async () => {
      try {
        const r = await fetch("/api/handoff/rotate-pin", { method: "POST" });
        if (r.ok) {
          const d = await r.json();
          handoffInfoCache = { ...(handoffInfoCache || {}), ...d };
          renderModal();
        }
      } catch { /* ignore */ }
    });
    host.querySelector("#handoffOpenLatestBtn")?.addEventListener("click", () => {
      const h = handoffInfoCache?.handoff;
      if (h) openHandoffPayloadPc(h);
    });
    // Command Palette (Ctrl+K) listeners (#49)
    const cmdkInput = host.querySelector("#cmdkInput");
    if (cmdkInput) {
      cmdkInput.focus();
      cmdkInput.setSelectionRange(cmdkInput.value.length, cmdkInput.value.length);
      cmdkInput.addEventListener("input", (e) => {
        cmdkQuery = e.target.value;
        renderModal();
      });
      cmdkInput.addEventListener("keydown", (e) => {
        if (e.key === "Enter") {
          const firstBtn = host.querySelector("[data-cmdk-movie], [data-cmdk-cmd], [data-cmdk-ai]");
          if (firstBtn) firstBtn.click();
        }
      });
    }
    host.querySelectorAll("[data-cmdk-movie]").forEach((b) => {
      b.addEventListener("click", () => {
        const m = findMovieById(b.dataset.cmdkMovie);
        activeModal = null;
        renderModal();
        if (m) openMovieDetail(m);
      });
    });
    host.querySelectorAll("[data-cmdk-ai]").forEach((b) => {
      b.addEventListener("click", () => {
        aiPrompt = b.dataset.cmdkAi || "подбери фильм на вечер";
        activeModal = "ai";
        renderModal();
        runAiAdvisor();
      });
    });
    host.querySelectorAll("[data-cmdk-cmd]").forEach((b) => {
      b.addEventListener("click", () => {
        const cmd = b.dataset.cmdkCmd;
        activeModal = null;
        if (cmd.startsWith("tab:")) {
          state.activeTab = cmd.slice(4);
          render();
        } else if (cmd === "act:roulette") {
          rouletteSkipped = new Set();
          roulettePick = pickRouletteMovie();
          activeModal = "roulette";
          renderModal();
        } else if (cmd === "act:wrapped") {
          activeModal = "wrapped";
          renderModal();
        } else if (cmd === "act:sync") {
          renderModal();
          if (authSession) syncWithCloud(false);
        } else if (cmd === "act:updates") {
          activeModal = "updates";
          renderModal();
          checkDesktopUpdates(false);
        } else if (cmd === "act:eco") {
          state.perfProfile = state.perfProfile === "ECO" ? "AUTO" : "ECO";
          applyTheme();
          saveState();
          renderModal();
        } else if (cmd === "act:winter") {
          state.winterMode = !state.winterMode;
          applyTheme();
          saveState();
          render();
        }
      });
    });
    // Roulette modal listeners (#33)
    host.querySelectorAll("[data-rl-filter]").forEach((b) => {
      b.addEventListener("click", () => {
        rouletteFilter = b.dataset.rlFilter;
        roulettePick = pickRouletteMovie();
        renderModal();
      });
    });
    host.querySelector("#rlSpinBtn")?.addEventListener("click", () => {
      roulettePick = pickRouletteMovie();
      renderModal();
    });
    host.querySelector("#rlSkipBtn")?.addEventListener("click", () => {
      if (roulettePick) rouletteSkipped.add(roulettePick.kpId);
      roulettePick = pickRouletteMovie();
      renderModal();
    });
    host.querySelector("#rlPlayBtn")?.addEventListener("click", () => {
      const m = roulettePick;
      activeModal = null;
      renderModal();
      if (m) openMovie(m);
    });
    // Wrapped modal listener (#34)
    host.querySelectorAll("[data-wrapped-open]").forEach((b) => {
      b.addEventListener("click", () => {
        const m = findMovieById(b.dataset.wrappedOpen);
        activeModal = null;
        renderModal();
        if (m) openMovieDetail(m);
      });
    });
    host.querySelectorAll("[data-ob-basis]").forEach((b) => {
      b.addEventListener("click", () => { state.basis = b.dataset.obBasis; renderModal(); });
    });
    host.querySelectorAll("[data-ob-model]").forEach((b) => {
      b.addEventListener("click", () => { state.aiModel = b.dataset.obModel; renderModal(); });
    });
    host.querySelector("#obSignInBtn")?.addEventListener("click", () => {
      state.onboardingDone = true;
      saveState();
      authTab = "signin";
      authError = "";
      authSuccess = "";
      activeModal = "account";
      render();
    });
    host.querySelector("#obRegisterBtn")?.addEventListener("click", () => {
      state.onboardingDone = true;
      saveState();
      authTab = "register";
      authError = "";
      authSuccess = "";
      activeModal = "account";
      render();
    });
    host.querySelector("#obDoneBtn")?.addEventListener("click", () => {
      state.onboardingDone = true;
      activeModal = null;
      saveState();
      render();
    });
    host.querySelectorAll("[data-set-theme]").forEach((b) => {
      b.addEventListener("click", () => {
        state.theme = b.dataset.setTheme;
        applyTheme();
        saveState();
        updateSidebar();
        renderModal();
      });
    });
    host.querySelectorAll("[data-set-accent]").forEach((b) => {
      b.addEventListener("click", () => {
        state.accent = b.dataset.setAccent;
        applyTheme();
        saveState();
        updateSidebar();
        renderModal();
      });
    });
    host.querySelectorAll("[data-set-bg]").forEach((b) => {
      b.addEventListener("click", () => {
        state.background = b.dataset.setBg;
        applyTheme();
        saveState();
        updateSidebar();
        renderModal();
      });
    });
    host.querySelector("#modalToggleWinterBtn")?.addEventListener("click", () => {
      state.winterMode = !state.winterMode;
      applyTheme();
      saveState();
      updateSidebar();
      renderModal();
    });
    host.querySelectorAll("[data-set-perf]").forEach((b) => {
      b.addEventListener("click", () => {
        state.perfProfile = b.dataset.setPerf || "AUTO";
        applyTheme();
        saveState();
        renderModal();
      });
    });
    host.querySelectorAll("[data-def-quality]").forEach((b) => {
      b.addEventListener("click", () => {
        state.defaultQuality = b.dataset.defQuality;
        saveState();
        updateSidebar();
        renderModal();
      });
    });
    host.querySelectorAll("[data-def-audio]").forEach((b) => {
      b.addEventListener("click", () => {
        state.defaultAudioPreset = b.dataset.defAudio;
        saveState();
        updateSidebar();
        renderModal();
      });
    });
    host.querySelector("#customVoiceoverInput")?.addEventListener("input", (e) => {
      state.defaultCustomVoiceover = e.target.value.slice(0, 48);
      saveState();
      updateSidebar();
    });
    host.querySelectorAll("[data-def-speed]").forEach((b) => {
      b.addEventListener("click", () => {
        state.defaultSpeed = b.dataset.defSpeed;
        saveState();
        updateSidebar();
        renderModal();
      });
    });
    host.querySelectorAll("[data-settings-basis]").forEach((b) => {
      b.addEventListener("click", () => {
        state.basis = b.dataset.settingsBasis;
        saveState();
        render();
        scheduleLiveRecommendationsRefresh(false);
      });
    });
    host.querySelector("#settingsRefreshRecsBtn")?.addEventListener("click", () => {
      scheduleLiveRecommendationsRefresh(true);
    });
    host.querySelector("#settingsClearHistoryBtn")?.addEventListener("click", () => {
      state.recent = [];
      state.progressMap = {};
      saveState();
      activeModal = null;
      render();
    });
    host.querySelectorAll("[data-ai-model]").forEach((b) => {
      b.addEventListener("click", () => { state.aiModel = b.dataset.aiModel; saveState(); renderModal(); });
    });
    host.querySelector("#geminiKeyInput")?.addEventListener("input", (e) => {
      state.geminiApiKey = e.target.value;
      saveState();
    });
    host.querySelector("#aiPromptInput")?.addEventListener("input", (e) => {
      aiPrompt = e.target.value;
    });
    host.querySelector("#aiSubmitBtn")?.addEventListener("click", () => runAiAdvisor());
    host.querySelectorAll("[data-play-id]").forEach((el) => {
      el.addEventListener("click", () => {
        const m = findMovieAny(el.dataset.playId);
        if (m) {
          activeModal = null;
          openMovie(m);
        }
      });
    });

    const aiGroup = host.querySelector("#aiSwipeGroup");
    if (aiGroup) {
      attachTelegramSwipeHandlers(aiGroup, (action, kpId) => {
        const m = findMovieAny(kpId);
        if (!m) return;
        if (action === "play") {
          activeModal = null;
          openMovie(m);
        } else if (action === "wishlist") {
          toggleMovieInWishlist(m);
        }
      });
    }

    host.querySelector("#importDraftInput")?.addEventListener("input", (e) => {
      importDraft = e.target.value;
      const btn = host.querySelector("#confirmImportBtn");
      const count = parseTitlesFromRaw(importDraft).length;
      if (btn) {
        btn.disabled = !count || ocrLoading;
        btn.textContent = count ? `Добавить (${count}) и найти` : "Вставьте список или выберите скриншот";
      }
    });
    host.querySelector("#ocrFileInput")?.addEventListener("change", (e) => {
      const f = e.target.files?.[0];
      if (f) processScreenshotFile(f);
    });
    host.querySelector("#confirmImportBtn")?.addEventListener("click", () => importRawText(importDraft));

    // Account & Cloud Sync modal events
    host.querySelectorAll("[data-auth-tab]").forEach((b) => {
      b.addEventListener("click", () => {
        authTab = b.dataset.authTab;
        authError = "";
        authSuccess = "";
        renderModal();
      });
    });
    host.querySelector("#authNameInput")?.addEventListener("input", (e) => { authForm.displayName = e.target.value; });
    host.querySelector("#authEmailInput")?.addEventListener("input", (e) => { authForm.email = e.target.value; });
    host.querySelector("#authPassInput")?.addEventListener("input", (e) => { authForm.password = e.target.value; });
    host.querySelector("#authRememberCheckbox")?.addEventListener("change", (e) => { authForm.rememberDevice = Boolean(e.target.checked); });
    const submitOnEnter = (e) => {
      if (e.key === "Enter" && !authBusy) handleAuthSubmit(authTab);
    };
    host.querySelector("#authEmailInput")?.addEventListener("keydown", submitOnEnter);
    host.querySelector("#authPassInput")?.addEventListener("keydown", submitOnEnter);
    host.querySelector("#authSubmitBtn")?.addEventListener("click", () => handleAuthSubmit(authTab));
    host.querySelector("#authSyncNowBtn")?.addEventListener("click", () => {
      authError = "";
      authSuccess = "";
      syncWithCloud(false);
    });
    host.querySelector("#authToggleRememberBtn")?.addEventListener("click", handleToggleRememberDevice);
    host.querySelector("#authToggleEditNameBtn")?.addEventListener("click", () => {
      authEditingName = !authEditingName;
      renderModal();
    });
    host.querySelector("#authCancelEditNameBtn")?.addEventListener("click", () => {
      authEditingName = false;
      renderModal();
    });
    host.querySelector("#authSaveEditNameBtn")?.addEventListener("click", () => {
      const val = host.querySelector("#authEditNameInput")?.value || "";
      handleUpdateDisplayName(val);
    });
    host.querySelector("#authSwitchAccountBtn")?.addEventListener("click", () => handleSignOut(true));
    host.querySelector("#authSignOutBtn")?.addEventListener("click", () => handleSignOut(false));

    // In-App Updater modal events
    host.querySelector("#updCheckNowBtn")?.addEventListener("click", () => checkDesktopUpdates(false));
    host.querySelector("#updDownloadBtn")?.addEventListener("click", startDesktopUpdateDownload);
    host.querySelector("#updCancelBtn")?.addEventListener("click", cancelDesktopUpdateDownload);
    host.querySelector("#updInstallBtn")?.addEventListener("click", launchDesktopUpdateInstaller);
    host.querySelector("#updBrowserBtn")?.addEventListener("click", () => {
      const url = updateState.release?.downloadUrl;
      if (url) {
        fetch("/api/update/open-url", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ url })
        }).catch(() => {});
      }
    });
    host.querySelector("#updToggleAutoCheckBtn")?.addEventListener("click", () => {
      saveDesktopUpdateConfig({ autoCheckOnLaunch: !(updateState.config?.autoCheckOnLaunch ?? true) }, false);
    });
    host.querySelector("#updToggleSettingsBtn")?.addEventListener("click", () => {
      updateShowSettings = !updateShowSettings;
      renderModal();
    });
    host.querySelectorAll("[data-upd-source]").forEach((b) => {
      b.addEventListener("click", () => saveDesktopUpdateConfig({ sourceType: b.dataset.updSource }, false));
    });
    host.querySelector("#updGithubRepoInput")?.addEventListener("input", (e) => { updateForm.githubRepo = e.target.value; });
    host.querySelector("#updCustomUrlInput")?.addEventListener("input", (e) => { updateForm.customManifestUrl = e.target.value; });
    host.querySelector("#updSaveConfigBtn")?.addEventListener("click", () => {
      saveDesktopUpdateConfig({
        githubRepo: updateForm.githubRepo,
        customManifestUrl: updateForm.customManifestUrl
      }, true);
    });
  }

  function render(preserveSearchFocus = false, forcePlayerRemount = false) {
    applyTheme();
    updateSidebar();
    const main = document.getElementById("mainContainer");
    const activeElId = preserveSearchFocus ? document.activeElement?.id : null;
    const selStart = preserveSearchFocus ? document.activeElement?.selectionStart : null;

    if (state.activeTab === "player" && state.activePlayerMovie) {
      const activeStream = playerStreams.find((s) => s.id === activeStreamId) || playerStreams[0] || null;
      const nextSig = `${state.activePlayerMovie.kpId}::${activeOfflinePlaybackItem?.id || ""}::${activeStream?.embedUrl || ""}::${playerStreamsLoading ? "loading" : "ready"}::${playerStreamError || ""}`;
      const existingMedia = document.getElementById("playerVideo") || document.getElementById("playerIframe");
      const inMain = existingMedia && main.contains(existingMedia);
      if (!forcePlayerRemount && inMain && mountedPlayerSignature === nextSig) {
        // Keep the live video element/iframe intact (prevents fullscreen exit/crash on button clicks or sync!)
        updatePlayerButtonsInPlace();
        renderUpdateBanner();
        renderMiniPlayer();
        renderModal();
        return;
      }
      const existingFrame = document.getElementById("playerIframe");
      const parkedFrame = (!forcePlayerRemount && mountedPlayerSignature === nextSig && existingFrame && !inMain)
        ? existingFrame
        : null;
      if (parkedFrame) {
        parkLivePlayerIframe();
      } else {
        destroyParkedPlayerIframe();
      }
      main.innerHTML = renderPlayer();
      if (parkedFrame) {
        const host = main.querySelector("#playerFrameHost");
        const freshFrame = main.querySelector("#playerIframe");
        if (host && freshFrame) {
          host.replaceChild(parkedFrame, freshFrame);
        }
      }
      mountedPlayerSignature = nextSig;
    } else {
      if (state.miniPlayerVisible && state.activePlayerMovie) {
        parkLivePlayerIframe();
      } else {
        destroyParkedPlayerIframe();
      }
      if (state.activeTab === "catalog") main.innerHTML = renderCatalog();
      else if (state.activeTab === "wishlist") main.innerHTML = renderWishlist();
      else if (state.activeTab === "watched") main.innerHTML = renderWatched();
      else if (state.activeTab === "favorites") main.innerHTML = renderFavorites();
      else if (state.activeTab === "downloads") main.innerHTML = renderDownloads();
      else if (state.activeTab === "detail") main.innerHTML = renderMovieDetail();
      else if (state.activeTab === "player") main.innerHTML = renderPlayer();
    }

    bindMainEvents();
    renderUpdateBanner();
    renderMiniPlayer();
    renderModal();
    setupPosterPrefetchObserver();

    if (activeElId) {
      const restored = document.getElementById(activeElId);
      if (restored) {
        restored.focus();
        if (typeof selStart === "number") restored.setSelectionRange(selStart, selStart);
      }
    }
  }

  document.querySelectorAll("[data-nav]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (state.activeTab === "player" && state.activePlayerMovie) {
        state.miniPlayerVisible = true;
      }
      state.activeTab = btn.dataset.nav;
      render();
    });
  });

  document.getElementById("btnOpenAccount")?.addEventListener("click", () => {
    authError = "";
    authSuccess = "";
    activeModal = "account";
    renderModal();
  });
  document.getElementById("btnOpenAi").addEventListener("click", () => { activeModal = "ai"; renderModal(); });
  document.getElementById("btnOpenImport").addEventListener("click", () => { state.activeTab = "wishlist"; activeModal = "import"; render(); });
  document.getElementById("btnRandomMovie").addEventListener("click", () => {
    const unwatched = CURATED.filter((m) => !state.watched.some((w) => w.kpId === m.kpId));
    const pool = unwatched.length ? unwatched : CURATED;
    openMovie(pool[Math.floor(Math.random() * pool.length)]);
  });
  document.getElementById("btnOpenAppearance")?.addEventListener("click", () => { activeModal = "appearance"; renderModal(); });
  document.getElementById("btnOpenSettings")?.addEventListener("click", () => { activeModal = "settings"; renderModal(); });
  document.getElementById("btnOpenUpdates")?.addEventListener("click", () => {
    activeModal = "updates";
    renderModal();
    if (updateState.status === "IDLE" || updateState.status === "ERROR") {
      checkDesktopUpdates(false);
    }
  });

  window.addEventListener("paste", (e) => {
    const items = e.clipboardData?.items || [];
    for (const item of items) {
      if (item.type.startsWith("image/")) {
        const file = item.getAsFile();
        if (file) {
          state.activeTab = "wishlist";
          render();
          processScreenshotFile(file);
          break;
        }
      }
    }
  });

  // Global keyboard shortcuts & Ctrl+K Command Palette (#49, #50)
  window.addEventListener("keydown", (e) => {
    const tag = (e.target && e.target.tagName) ? e.target.tagName.toLowerCase() : "";
    const inField = tag === "input" || tag === "textarea";
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
      e.preventDefault();
      cmdkQuery = "";
      activeModal = activeModal === "cmdk" ? null : "cmdk";
      renderModal();
      return;
    }
    if (!inField && !e.ctrlKey && !e.altKey && !e.metaKey && e.key === "/") {
      e.preventDefault();
      cmdkQuery = "";
      activeModal = "cmdk";
      renderModal();
      return;
    }
    if (e.key === "Escape") {
      if (activeModal && activeModal !== "onboarding") {
        activeModal = null;
        renderModal();
      } else if (state.activeTab === "player" && state.activePlayerMovie) {
        minimizePlayer();
      }
      return;
    }
    if (e.altKey && !inField) {
      const tabByKey = { "1": "catalog", "2": "wishlist", "3": "watched", "4": "favorites" };
      if (tabByKey[e.key]) {
        e.preventDefault();
        if (state.activeTab === "player" && state.activePlayerMovie) state.miniPlayerVisible = true;
        state.activeTab = tabByKey[e.key];
        render();
      }
    }
  });

  document.addEventListener("visibilitychange", syncWinterSnowLoop);
  initBatteryPerfWatcher();

  function triggerDownloadFile(filename, content, mimeType) {
    const blob = new Blob([content], { type: mimeType });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  // ========================
  // Series Tracker SxxExx (#23), Timecode Notes (#24) & LAN Handoff (#14 / #84)
  // ========================
  const revealedSpoilerNoteIds = new Set();
  let handoffInfoCache = null;
  let lastNotifiedHandoffTs = 0;

  function epCodePc(season, episode) {
    return `S${String(Math.max(1, season)).padStart(2, "0")}E${String(Math.max(1, episode)).padStart(2, "0")}`;
  }

  function formatDurationClock(sec) {
    const s = Math.max(0, Math.floor(Number(sec) || 0));
    const h = Math.floor(s / 3600);
    const m = Math.floor((s % 3600) / 60);
    const r = s % 60;
    return h > 0
      ? `${h}:${String(m).padStart(2, "0")}:${String(r).padStart(2, "0")}`
      : `${String(m).padStart(2, "0")}:${String(r).padStart(2, "0")}`;
  }

  function parseClockSeconds(raw) {
    const parts = String(raw || "").trim().split(":").map((x) => Number(x.trim())).filter((n) => !Number.isNaN(n) && n >= 0);
    if (parts.length === 1) return Math.floor(parts[0]);
    if (parts.length === 2) return Math.floor(parts[0] * 60 + parts[1]);
    if (parts.length === 3) return Math.floor(parts[0] * 3600 + parts[1] * 60 + parts[2]);
    return 0;
  }

  function getSeriesStatePc(kpId) {
    state.seriesProgress = state.seriesProgress || {};
    const cur = state.seriesProgress[kpId] || { seasonCount: 1, episodesPerSeason: 10, currentSeason: 1, watchedEpisodes: [] };
    return {
      seasonCount: Math.max(1, Number(cur.seasonCount) || 1),
      episodesPerSeason: Math.max(1, Number(cur.episodesPerSeason) || 10),
      currentSeason: Math.max(1, Number(cur.currentSeason) || 1),
      watchedEpisodes: Array.isArray(cur.watchedEpisodes) ? cur.watchedEpisodes : []
    };
  }

  function nextUnwatchedEpPc(sp) {
    const set = new Set(sp.watchedEpisodes);
    for (let s = 1; s <= sp.seasonCount; s++) {
      for (let e = 1; e <= sp.episodesPerSeason; e++) {
        if (!set.has(epCodePc(s, e))) return { s, e, code: epCodePc(s, e) };
      }
    }
    return null;
  }

  function toggleSeriesEpisodePc(kpId, season, episode) {
    const sp = getSeriesStatePc(kpId);
    const code = epCodePc(season, episode);
    const set = new Set(sp.watchedEpisodes);
    if (set.has(code)) set.delete(code);
    else set.add(code);
    state.seriesProgress[kpId] = {
      ...sp,
      seasonCount: Math.max(sp.seasonCount, season),
      episodesPerSeason: Math.max(sp.episodesPerSeason, episode),
      currentSeason: season,
      watchedEpisodes: [...set].sort()
    };
    saveState();
    render();
  }

  function markNextSeriesEpisodePc(kpId) {
    const sp = getSeriesStatePc(kpId);
    const next = nextUnwatchedEpPc(sp);
    if (next) toggleSeriesEpisodePc(kpId, next.s, next.e);
  }

  function selectSeriesSeasonPc(kpId, season) {
    const sp = getSeriesStatePc(kpId);
    state.seriesProgress[kpId] = { ...sp, seasonCount: Math.max(sp.seasonCount, season), currentSeason: season };
    saveState();
    render();
  }

  function addSeriesSeasonPc(kpId) {
    const sp = getSeriesStatePc(kpId);
    const nextSeason = Math.min(30, sp.seasonCount + 1);
    selectSeriesSeasonPc(kpId, nextSeason);
  }

  function addSeriesEpisodeSlotPc(kpId) {
    const sp = getSeriesStatePc(kpId);
    state.seriesProgress[kpId] = { ...sp, episodesPerSeason: Math.min(60, sp.episodesPerSeason + 2) };
    saveState();
    render();
  }

  function renderSeriesTrackerCard(kpId) {
    const sp = getSeriesStatePc(kpId);
    const watchedSet = new Set(sp.watchedEpisodes);
    const total = sp.seasonCount * sp.episodesPerSeason;
    const pct = total > 0 ? Math.min(100, Math.round((watchedSet.size / total) * 100)) : 0;
    const next = nextUnwatchedEpPc(sp);
    const season = Math.min(sp.currentSeason, sp.seasonCount);

    return `
      <div class="rating-card" style="display:flex;flex-direction:column;gap:10px;">
        <div class="rating-header">
          <div>
            <div style="font-size:14px;font-weight:600;">Трекер серий</div>
            <div class="section-sub">${next ? `Просмотрено ${watchedSet.size} из ${total} · Далее ${next.code}` : `Все ${watchedSet.size} серий отмечены`}</div>
          </div>
          ${next ? `<button class="filter-chip active" id="seriesMarkNextBtn">✓ ${next.code}</button>` : ""}
        </div>
        <div style="height:5px;border-radius:99px;background:rgba(255,255,255,0.08);overflow:hidden;">
          <div style="height:100%;width:${pct}%;background:var(--mauve-accent);"></div>
        </div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          ${Array.from({ length: sp.seasonCount }, (_, i) => i + 1).map((s) => `
            <button class="filter-chip ${s === season ? "active" : ""}" data-ep-season="${s}">Сезон ${s}</button>
          `).join("")}
          <button class="filter-chip" id="seriesAddSeasonBtn">+ Сезон</button>
        </div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          ${Array.from({ length: sp.episodesPerSeason }, (_, i) => i + 1).map((ep) => {
            const code = epCodePc(season, ep);
            const done = watchedSet.has(code);
            return `<button class="rating-pill ${done ? "active" : ""}" style="min-width:44px;padding:0 8px;" data-ep-toggle="${season}:${ep}">${done ? "✓ " : ""}E${String(ep).padStart(2, "0")}</button>`;
          }).join("")}
          <button class="rating-pill" style="min-width:64px;padding:0 8px;" id="seriesAddEpSlotBtn">+2 серии</button>
        </div>
      </div>
    `;
  }

  function promptAddTimecodeNotePc(kpId) {
    const defSec = state.progressMap?.[kpId]?.positionSeconds || 0;
    const rawTime = prompt("Таймкод (ММ:СС или Ч:ММ:СС):", formatDurationClock(defSec));
    if (rawTime === null) return;
    const text = prompt("Текст заметки (цитата, момент или саундтрек):");
    if (!text || !text.trim()) return;
    const isSpoiler = confirm("Скрыть эту заметку под шторкой спойлера? (ОК — скрыть, Отмена — показывать сразу)");
    state.timecodeNotes = state.timecodeNotes || {};
    const list = Array.isArray(state.timecodeNotes[kpId]) ? state.timecodeNotes[kpId] : [];
    list.push({
      id: `note_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
      kpId,
      positionSeconds: parseClockSeconds(rawTime),
      text: text.trim(),
      isSpoiler,
      createdAtEpochMs: Date.now()
    });
    list.sort((a, b) => a.positionSeconds - b.positionSeconds);
    state.timecodeNotes[kpId] = list;
    saveState();
    render();
  }

  function deleteTimecodeNotePc(kpId, noteId) {
    if (!state.timecodeNotes?.[kpId]) return;
    state.timecodeNotes[kpId] = state.timecodeNotes[kpId].filter((n) => n.id !== noteId);
    saveState();
    render();
  }

  function renderTimecodeNotesCard(kpId) {
    const notes = (state.timecodeNotes && state.timecodeNotes[kpId]) || [];
    return `
      <div class="rating-card" style="display:flex;flex-direction:column;gap:10px;">
        <div class="rating-header">
          <div style="font-size:14px;font-weight:600;">Таймкод-заметки (${notes.length})</div>
          <button class="filter-chip" id="detailAddNoteBtn">+ Заметка</button>
        </div>
        ${notes.length ? notes.map((n) => {
          const revealed = !n.isSpoiler || revealedSpoilerNoteIds.has(n.id);
          return `
            <div style="display:flex;align-items:flex-start;gap:10px;padding:8px 10px;border-radius:10px;background:rgba(255,255,255,0.035);">
              <button class="filter-chip active" data-note-jump="${n.positionSeconds}" style="flex-shrink:0;">▶ ${formatDurationClock(n.positionSeconds)}</button>
              <div style="flex:1;font-size:13px;line-height:1.4;">
                ${revealed
                  ? `<span>${esc(n.text)}</span>${n.isSpoiler ? ` <button style="font-size:11px;color:var(--mauve-text-muted);cursor:pointer;margin-left:6px;" data-note-reveal="${esc(n.id)}">(скрыть)</button>` : ""}`
                  : `<button class="filter-chip" data-note-reveal="${esc(n.id)}">Спойлер · нажмите, чтобы открыть</button>`}
              </div>
              <button style="color:var(--mauve-text-muted);cursor:pointer;font-size:14px;" data-note-del="${esc(n.id)}" title="Удалить">✕</button>
            </div>
          `;
        }).join("") : `<div class="section-sub">Сохраняйте цитаты и моменты с привязкой к минуте фильма и защитой от спойлеров.</div>`}
      </div>
    `;
  }

  function broadcastLocalHandoff(movie) {
    if (!movie || !movie.kpId) return;
    const pos = state.progressMap?.[movie.kpId]?.positionSeconds || 0;
    fetch("/api/handoff/push", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        kpId: String(movie.kpId),
        title: movie.title || `Фильм #${movie.kpId}`,
        mediaType: movie.mediaType || "FILM",
        positionSeconds: pos,
        posterUrl: movie.posterUrl || "",
        fromDevice: "Mauve PC"
      })
    }).catch(() => {});
  }

  function openHandoffPayloadPc(h) {
    if (!h || !h.kpId) return;
    const existing = findMovieById(String(h.kpId));
    const movie = existing || {
      kpId: String(h.kpId),
      title: h.title || `Фильм #${h.kpId}`,
      mediaType: h.mediaType || "FILM",
      year: 0,
      ratingKp: 0,
      genres: [],
      posterUrl: h.posterUrl || `https://st.kp.yandex.net/images/film_big/${h.kpId}.jpg`,
      synopsis: ""
    };
    if (h.positionSeconds > 0) {
      state.progressMap[movie.kpId] = {
        kpId: movie.kpId,
        positionSeconds: h.positionSeconds,
        durationSeconds: state.progressMap[movie.kpId]?.durationSeconds || 0,
        updatedAtEpochMs: Date.now()
      };
      saveState();
    }
    activeModal = null;
    renderModal();
    openMovie(movie);
  }

  async function refreshHandoffInfo(openModalAfter = false) {
    try {
      const r = await fetch("/api/handoff/info");
      if (r.ok) {
        handoffInfoCache = await r.json();
        const sub = document.getElementById("sidebarHandoffSub");
        if (sub && handoffInfoCache?.pin) {
          sub.textContent = `PIN ${handoffInfoCache.pin}`;
        }
        if (openModalAfter) {
          activeModal = "handoff";
          renderModal();
        }
      }
    } catch { /* ignore */ }
  }

  async function pollIncomingHandoff() {
    if (document.hidden || isFullscreenActive()) return;
    try {
      const r = await fetch("/api/handoff/latest");
      if (!r.ok) return;
      const d = await r.json();
      const h = d?.handoff;
      if (!h || !h.isRemoteOrigin || !h.updatedAtEpochMs) return;
      if (h.updatedAtEpochMs <= lastNotifiedHandoffTs) return;
      lastNotifiedHandoffTs = h.updatedAtEpochMs;
      if (handoffInfoCache) handoffInfoCache.handoff = h;
      const timeHint = h.positionSeconds > 0 ? ` (${formatDurationClock(h.positionSeconds)})` : "";
      const go = confirm(`Принято по Handoff от ${h.fromDevice || "устройства"}:\n«${h.title}»${timeHint}\n\nОткрыть сейчас в плеере Mauve PC?`);
      if (go) openHandoffPayloadPc(h);
    } catch { /* ignore */ }
  }

  let activeCollectionFilterId = "";

  function promptCreateCollectionPc(initialKpId) {
    const name = prompt("Название новой коллекции (например: На выходные, Космос):");
    if (!name || !name.trim()) return null;
    const emoji = prompt("Эмодзи для папки (можно оставить 🎬):", "🎬") || "🎬";
    state.collections = Array.isArray(state.collections) ? state.collections : [];
    const col = {
      id: `col_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
      name: name.trim().slice(0, 40),
      emoji: emoji.trim().slice(0, 4) || "🎬",
      kpIds: initialKpId ? [String(initialKpId)] : [],
      createdAtEpochMs: Date.now()
    };
    state.collections.unshift(col);
    saveState();
    render();
    return col;
  }

  function promptAddToCollectionPc(kpId) {
    const id = String(kpId || "");
    if (!id) return;
    state.collections = Array.isArray(state.collections) ? state.collections : [];
    if (!state.collections.length) {
      promptCreateCollectionPc(id);
      return;
    }
    const listText = state.collections
      .map((c, i) => `${i + 1}. ${c.emoji || "🎬"} ${c.name} (${(c.kpIds || []).includes(id) ? "✓ добавлен" : (c.kpIds || []).length})`)
      .join("\n");
    const choice = prompt(`Введите номер папки чтобы добавить/убрать, или 0 чтобы создать новую:\n\n${listText}`, "1");
    if (choice === null) return;
    const num = Number(choice.trim());
    if (num === 0) {
      promptCreateCollectionPc(id);
      return;
    }
    const col = state.collections[num - 1];
    if (!col) return;
    const set = new Set(col.kpIds || []);
    if (set.has(id)) set.delete(id);
    else set.add(id);
    col.kpIds = [...set];
    saveState();
    render();
  }

  function exportLibraryJsonFile() {
    const flatNotes = [];
    for (const [kpId, list] of Object.entries(state.timecodeNotes || {})) {
      if (Array.isArray(list)) {
        for (const n of list) flatNotes.push({ ...n, kpId });
      }
    }
    const payload = {
      app: "Mauve",
      schemaVersion: 2,
      exportedAtEpochMs: Date.now(),
      favorites: state.favorites || [],
      liked: state.liked || [],
      watched: state.watched || [],
      userRatings: state.userRatings || {},
      wishlist: (state.wishlist || []).map((w) => ({
        rawTitle: w.rawTitle,
        completed: Boolean(w.completed),
        kpId: w.movie?.kpId || ""
      })),
      progressMap: state.progressMap || {},
      seriesProgress: state.seriesProgress || {},
      timecodeNotes: flatNotes,
      collections: state.collections || []
    };
    triggerDownloadFile("mauve-backup.json", JSON.stringify(payload, null, 2), "application/json;charset=utf-8");
  }

  function exportLibraryCsvFile() {
    const cell = (v) => {
      const s = String(v ?? "").replace(/\r?\n/g, " ");
      return /[",;]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
    };
    const favIds = new Set((state.favorites || []).map((m) => m.kpId));
    const likedIds = new Set((state.liked || []).map((m) => m.kpId));
    const watchedIds = new Set((state.watched || []).map((m) => m.kpId));
    const combined = new Map();
    [...(state.watched || []), ...(state.favorites || []), ...(state.liked || [])].forEach((m) => {
      if (m && m.kpId && !combined.has(m.kpId)) combined.set(m.kpId, m);
    });
    const rows = ["\uFEFFКатегория,kpId,Название,Оригинал,Год,Тип,Рейтинг КП,Личная оценка,Жанры,Статус"];
    for (const m of combined.values()) {
      const st = [
        watchedIds.has(m.kpId) ? "Просмотрено" : "",
        favIds.has(m.kpId) ? "Избранное" : "",
        likedIds.has(m.kpId) ? "Нравится" : ""
      ].filter(Boolean).join(" · ");
      rows.push([
        "Библиотека", m.kpId, m.title, m.originalTitle || "", m.year || "",
        m.mediaType === "SERIES" ? "Сериал" : "Фильм",
        m.ratingKp ? Number(m.ratingKp).toFixed(1) : "",
        state.userRatings?.[m.kpId] || "",
        (m.genres || []).join("; "), st
      ].map(cell).join(","));
    }
    for (const w of state.wishlist || []) {
      const m = w.movie;
      rows.push([
        "Список желаний", m?.kpId || "", m?.title || w.rawTitle, m?.originalTitle || "", m?.year || "",
        m?.mediaType === "SERIES" ? "Сериал" : "Фильм",
        m?.ratingKp ? Number(m.ratingKp).toFixed(1) : "",
        (m && state.userRatings?.[m.kpId]) || "",
        (m?.genres || []).join("; "),
        w.completed ? "Выполнено" : "В планах"
      ].map(cell).join(","));
    }
    triggerDownloadFile("mauve-library.csv", rows.join("\r\n"), "text/csv;charset=utf-8");
  }

  function importLibraryJsonText(rawText) {
    try {
      const parsed = JSON.parse(rawText);
      let added = 0;
      const mergeList = (key, incoming) => {
        if (!Array.isArray(incoming)) return;
        const existingIds = new Set((state[key] || []).map((m) => m.kpId));
        for (const m of incoming) {
          if (m && m.kpId && m.title && !existingIds.has(String(m.kpId))) {
            state[key].unshift({ ...m, kpId: String(m.kpId) });
            existingIds.add(String(m.kpId));
            markMovieMutated(String(m.kpId));
            added++;
          }
        }
      };
      mergeList("favorites", parsed.favorites);
      mergeList("liked", parsed.liked);
      mergeList("watched", parsed.watched);
      if (parsed.userRatings && typeof parsed.userRatings === "object") {
        for (const [kpId, score] of Object.entries(parsed.userRatings)) {
          const n = Number(score);
          if (kpId && n >= 1 && n <= 10) {
            state.userRatings[kpId] = n;
            markMovieMutated(kpId);
            added++;
          }
        }
      }
      if (parsed.progressMap && typeof parsed.progressMap === "object") {
        for (const [kpId, p] of Object.entries(parsed.progressMap)) {
          const cur = state.progressMap[kpId];
          if (p && Number(p.positionSeconds) > Number(cur?.positionSeconds || 0)) {
            state.progressMap[kpId] = p;
            added++;
          }
        }
      }
      if (parsed.seriesProgress && typeof parsed.seriesProgress === "object") {
        state.seriesProgress = state.seriesProgress || {};
        for (const [kpId, incoming] of Object.entries(parsed.seriesProgress)) {
          if (!kpId || !incoming) continue;
          const cur = getSeriesStatePc(kpId);
          const mergedSet = new Set([...cur.watchedEpisodes, ...(incoming.watchedEpisodes || [])]);
          state.seriesProgress[kpId] = {
            seasonCount: Math.max(cur.seasonCount, Number(incoming.seasonCount) || 1),
            episodesPerSeason: Math.max(cur.episodesPerSeason, Number(incoming.episodesPerSeason) || 10),
            currentSeason: Number(incoming.currentSeason) || cur.currentSeason,
            watchedEpisodes: [...mergedSet].sort()
          };
          added++;
        }
      }
      if (Array.isArray(parsed.timecodeNotes)) {
        state.timecodeNotes = state.timecodeNotes || {};
        for (const n of parsed.timecodeNotes) {
          if (!n || !n.id || !n.kpId || !n.text) continue;
          const list = Array.isArray(state.timecodeNotes[n.kpId]) ? state.timecodeNotes[n.kpId] : [];
          if (!list.some((ex) => ex.id === n.id)) {
            list.push({
              id: String(n.id),
              kpId: String(n.kpId),
              positionSeconds: Math.max(0, Number(n.positionSeconds) || 0),
              text: String(n.text),
              isSpoiler: Boolean(n.isSpoiler),
              createdAtEpochMs: Number(n.createdAtEpochMs) || Date.now()
            });
            list.sort((a, b) => a.positionSeconds - b.positionSeconds);
            state.timecodeNotes[n.kpId] = list;
            added++;
          }
        }
      }
      if (Array.isArray(parsed.collections)) {
        state.collections = Array.isArray(state.collections) ? state.collections : [];
        const existingColIds = new Set(state.collections.map((c) => c.id));
        for (const c of parsed.collections) {
          if (c && c.id && c.name && !existingColIds.has(c.id)) {
            state.collections.push({
              id: String(c.id),
              name: String(c.name).slice(0, 40),
              emoji: String(c.emoji || "🎬").slice(0, 4),
              kpIds: Array.isArray(c.kpIds) ? c.kpIds.map(String) : [],
              createdAtEpochMs: Number(c.createdAtEpochMs) || Date.now()
            });
            existingColIds.add(c.id);
            added++;
          }
        }
      }
      if (Array.isArray(parsed.wishlist)) {
        const existingTitles = new Set((state.wishlist || []).map((w) => w.rawTitle.toLowerCase()));
        const newTitles = parsed.wishlist
          .map((w) => String(w?.rawTitle || "").trim())
          .filter((t) => t && !existingTitles.has(t.toLowerCase()));
        if (newTitles.length) {
          importRawText(newTitles.join("\n"));
          added += newTitles.length;
        }
      }
      saveState();
      render();
      alert(`Импорт завершён · добавлено/обновлено записей: ${added}`);
    } catch {
      alert("Не удалось прочитать файл резервной копии JSON.");
    }
  }

  function updateIncognitoSidebarUi() {
    const sub = document.getElementById("sidebarIncognitoSub");
    const badge = document.getElementById("sidebarIncognitoBadge");
    const btn = document.getElementById("btnToggleIncognito");
    if (sub) sub.textContent = isIncognitoMode ? "Вкл · просмотры не пишутся" : "Выкл · история сохраняется";
    if (badge) badge.textContent = isIncognitoMode ? "Вкл" : "Выкл";
    if (btn) btn.classList.toggle("active", isIncognitoMode);
  }

  document.getElementById("btnOpenHandoff")?.addEventListener("click", () => {
    refreshHandoffInfo(true);
  });
  document.getElementById("btnToggleIncognito")?.addEventListener("click", () => {
    isIncognitoMode = !isIncognitoMode;
    updateIncognitoSidebarUi();
  });
  document.getElementById("btnExportJson")?.addEventListener("click", exportLibraryJsonFile);
  document.getElementById("btnExportCsv")?.addEventListener("click", exportLibraryCsvFile);
  document.getElementById("btnImportJson")?.addEventListener("click", () => {
    document.getElementById("importJsonFileInput")?.click();
  });
  document.getElementById("importJsonFileInput")?.addEventListener("change", (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => importLibraryJsonText(String(reader.result || ""));
    reader.readAsText(file, "utf-8");
    e.target.value = "";
  });

  const versionEl = document.getElementById("sidebarVersion");
  fetch("/api/version")
    .then((r) => (r.ok ? r.json() : null))
    .then((data) => {
      if (data?.version) {
        updateState.currentVersion = data.version;
        if (versionEl) versionEl.textContent = `Mauve v${data.version}`;
        updateSidebar();
      }
    })
    .catch(() => {
      if (versionEl) versionEl.textContent = "Mauve v1.10.0";
    });

  render();
  fetchPcDownloads(true);
  scheduleLiveRecommendationsRefresh(false);
  refreshHandoffInfo(false);
  setInterval(pollIncomingHandoff, 4000);

  // Initialize updater status & run silent GitHub update check (auto-downloads EXE on Windows)
  pollUpdateStatus().then(() => {
    if (updateState.config?.autoCheckOnLaunch !== false) {
      checkDesktopUpdates(true);
    }
  });
  setInterval(() => {
    if (!document.hidden && !isFullscreenActive() && updateState.config?.autoCheckOnLaunch !== false && updateState.status !== "DOWNLOADING") {
      checkDesktopUpdates(true);
    }
  }, 30 * 60 * 1000);

  restoreRememberedDeviceSession();
  window.addEventListener("online", () => {
    if (authSession && !isFullscreenActive()) syncWithCloud(true);
  });
  window.addEventListener("focus", () => {
    if (authSession && !isFullscreenActive() && state.activeTab !== "player" && Date.now() - (syncState.lastSyncedAtMs || 0) > 15_000) {
      syncWithCloud(true);
    }
  });
  setInterval(() => {
    if (authSession && !document.hidden && !isFullscreenActive()) syncWithCloud(true);
  }, 45_000);
})();
