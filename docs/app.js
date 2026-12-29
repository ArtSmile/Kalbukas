(function () {
  "use strict";

  var REPO_API = "https://api.github.com/repos/ArtSmile/Kalbukas/releases/latest";
  var TRUSTED_HOSTS = {
    "github.com": true,
    "objects.githubusercontent.com": true
  };

  var QUESTIONS = [
    {
      caseLabel: "Įnagininkas (Кем? Чем?)",
      before: "Aš geriu kavą su ",
      after: ".",
      translation: "Я пью кофе с молоком.",
      audio: "audio/q1.ogg",
      options: ["pienu", "pienas", "pieno"],
      answer: 0,
      tip: "Предлог su требует творительного падежа (Įnagininkas): pienas -> pienu."
    },
    {
      caseLabel: "Vietininkas (Где?)",
      before: "Mes gyvename ",
      after: ".",
      translation: "Мы живём в старом городе.",
      audio: "audio/q2.ogg",
      options: ["senamiestį", "senamiesčio", "senamiestyje"],
      answer: 2,
      tip: "Место отвечает на вопрос kur? и ставится в Vietininkas: senamiestis -> senamiestyje."
    },
    {
      caseLabel: "Kilmininkas (Чего?)",
      before: "Klausausi lietuviškos ",
      after: ".",
      translation: "Я слушаю литовскую музыку.",
      audio: "audio/q3.ogg",
      options: ["muzika", "muzikos", "muziką"],
      answer: 1,
      tip: "Глагол klausytis управляет родительным падежом (Kilmininkas): muzika -> muzikos."
    }
  ];

  // Theme toggle: auto -> light -> dark
  var themeBtn = document.getElementById("theme-toggle");
  var themeStatus = document.getElementById("theme-status");
  var colorSchemeQuery = window.matchMedia ? window.matchMedia("(prefers-color-scheme: dark)") : null;

  function syncThemeColorMeta() {
    var mode = document.documentElement.dataset.theme;
    var isDark = mode === "dark" || (!mode && colorSchemeQuery && colorSchemeQuery.matches);
    var targetColor = isDark ? "#0A0B0D" : "#F4E9E1";
    var metas = document.querySelectorAll('meta[name="theme-color"]');
    if (metas.length) {
      metas.forEach(function (meta) {
        meta.setAttribute("content", targetColor);
      });
    }
    var label = mode === "light" ? "Тема: светлая" : mode === "dark" ? "Тема: тёмная" : "Тема: системная";
    if (themeBtn) {
      themeBtn.setAttribute("title", label);
      themeBtn.setAttribute("aria-label", label + ". Нажми, чтобы переключить");
    }
    if (themeStatus) {
      themeStatus.textContent = label;
    }
  }

  function applyTheme(mode) {
    if (mode === "light" || mode === "dark") {
      document.documentElement.dataset.theme = mode;
      try { localStorage.setItem("kalbukas-theme", mode); } catch (e) {}
    } else {
      delete document.documentElement.dataset.theme;
      try { localStorage.removeItem("kalbukas-theme"); } catch (e) {}
    }
    syncThemeColorMeta();
  }

  if (themeBtn) {
    themeBtn.addEventListener("click", function () {
      var current = document.documentElement.dataset.theme;
      var next = !current ? "light" : current === "light" ? "dark" : "auto";
      applyTheme(next);
    });
  }

  if (colorSchemeQuery) {
    var onSystemSchemeChange = function () {
      if (!document.documentElement.dataset.theme) {
        syncThemeColorMeta();
      }
    };
    if (colorSchemeQuery.addEventListener) {
      colorSchemeQuery.addEventListener("change", onSystemSchemeChange);
    } else if (colorSchemeQuery.addListener) {
      colorSchemeQuery.addListener(onSystemSchemeChange);
    }
  }
  syncThemeColorMeta();

  // Dynamic GitHub Releases APK resolution
  var downloadBtn = document.getElementById("download-btn");
  var releaseMeta = document.getElementById("release-meta");
  var releaseStatus = document.getElementById("release-status");
  var releaseHash = document.getElementById("release-hash");
  var fallbackUrl = downloadBtn ? (downloadBtn.getAttribute("data-fallback") || downloadBtn.getAttribute("href")) : "";
  var resolvedDownloadUrl = "";
  var pendingDownload = false;

  function formatMegabytes(bytes) {
    if (typeof bytes !== "number" || !isFinite(bytes) || bytes <= 0) {
      return "";
    }
    var mb = (bytes / (1024 * 1024)).toFixed(1).replace(".", ",");
    return mb + " МБ";
  }

  function isTrustedHttpsUrl(urlString) {
    try {
      var parsed = new URL(urlString);
      return parsed.protocol === "https:" && Boolean(TRUSTED_HOSTS[parsed.hostname]);
    } catch (e) {
      return false;
    }
  }

  function pickApkAsset(assets) {
    if (!Array.isArray(assets)) {
      return null;
    }
    return assets.find(function (asset) {
      var name = String((asset && asset.name) || "").toLowerCase();
      return name.endsWith(".apk") && name.indexOf("debug") === -1;
    }) || null;
  }

  function finishDownloadRequest(url) {
    if (downloadBtn) {
      downloadBtn.removeAttribute("aria-busy");
    }
    if (pendingDownload && url) {
      pendingDownload = false;
      window.location.href = url;
    }
  }

  var fetchPromise = (function loadLatestRelease() {
    if (!window.fetch || !downloadBtn) {
      return Promise.resolve(fallbackUrl);
    }
    var controller = typeof AbortController === "function" ? new AbortController() : null;
    var timeoutId = controller ? setTimeout(function () { controller.abort(); }, 7000) : null;

    return fetch(REPO_API, {
      headers: { "Accept": "application/vnd.github+json" },
      signal: controller ? controller.signal : undefined
    })
      .then(function (res) {
        if (!res.ok) {
          throw new Error("HTTP " + res.status);
        }
        return res.json();
      })
      .then(function (release) {
        var asset = pickApkAsset(release && release.assets);
        var url = asset && asset.browser_download_url;
        if (!url || !isTrustedHttpsUrl(url)) {
          throw new Error("No valid APK asset");
        }
        resolvedDownloadUrl = url;
        downloadBtn.setAttribute("href", url);

        var tag = (release && release.tag_name) || "latest";
        var sizeLabel = formatMegabytes(asset.size);
        if (releaseMeta) {
          releaseMeta.textContent = sizeLabel ? tag + " · " + sizeLabel : tag;
        }
        if (releaseStatus) {
          releaseStatus.textContent = "Актуальный релиз с GitHub: " + tag;
        }
        if (releaseHash && typeof asset.digest === "string" && asset.digest.indexOf("sha256:") === 0) {
          var fullHex = asset.digest.slice(7);
          releaseHash.textContent = "SHA-256: " + fullHex.slice(0, 12) + "...";
          releaseHash.hidden = false;
        }
        finishDownloadRequest(url);
        return url;
      })
      .catch(function () {
        resolvedDownloadUrl = fallbackUrl;
        if (releaseStatus) {
          releaseStatus.textContent = "Прямая ссылка на последний проверенный релиз v1.5.0.";
        }
        finishDownloadRequest(fallbackUrl);
        return fallbackUrl;
      })
      .finally(function () {
        if (timeoutId) {
          clearTimeout(timeoutId);
        }
      });
  })();

  if (downloadBtn) {
    downloadBtn.addEventListener("click", function (event) {
      if (resolvedDownloadUrl) {
        return;
      }
      event.preventDefault();
      pendingDownload = true;
      downloadBtn.setAttribute("aria-busy", "true");
      if (releaseStatus) {
        releaseStatus.textContent = "Проверяю последнюю версию на GitHub...";
      }
      fetchPromise.then(function (url) {
        if (pendingDownload) {
          finishDownloadRequest(url || fallbackUrl);
        }
      });
    });
  }

  // Interactive 3-question mini-lesson
  var counterEl = document.getElementById("demo-counter");
  var caseEl = document.getElementById("demo-case");
  var sentenceEl = document.getElementById("demo-sentence");
  var translationEl = document.getElementById("demo-translation");
  var optionsEl = document.getElementById("demo-options");
  var feedbackEl = document.getElementById("demo-feedback");
  var feedbackTextEl = document.getElementById("demo-feedback-text");
  var nextBtn = document.getElementById("demo-next");
  var audioBtn = document.getElementById("audio-btn");

  var currentIndex = 0;
  var answered = false;
  var currentAudio = null;

  function stopAudio() {
    if (currentAudio) {
      currentAudio.pause();
      currentAudio.currentTime = 0;
      currentAudio = null;
    }
    if (audioBtn) {
      audioBtn.classList.remove("is-playing");
      audioBtn.setAttribute("aria-pressed", "false");
    }
  }

  function playCurrentAudio() {
    var item = QUESTIONS[currentIndex];
    if (!item || !audioBtn) {
      return;
    }
    if (audioBtn.classList.contains("is-playing")) {
      stopAudio();
      return;
    }
    stopAudio();
    var audio = new Audio(item.audio);
    currentAudio = audio;
    audioBtn.classList.add("is-playing");
    audioBtn.setAttribute("aria-pressed", "true");

    audio.addEventListener("ended", stopAudio);
    audio.addEventListener("error", stopAudio);
    var playPromise = audio.play();
    if (playPromise && typeof playPromise.catch === "function") {
      playPromise.catch(function () {
        stopAudio();
      });
    }
  }

  function renderQuestion() {
    var item = QUESTIONS[currentIndex];
    answered = false;
    stopAudio();

    counterEl.textContent = (currentIndex + 1) + " / " + QUESTIONS.length;
    caseEl.textContent = item.caseLabel;
    translationEl.textContent = item.translation;

    sentenceEl.textContent = "";
    sentenceEl.appendChild(document.createTextNode(item.before));
    var blank = document.createElement("span");
    blank.className = "blank-slot";
    blank.id = "demo-blank";
    blank.textContent = "...";
    sentenceEl.appendChild(blank);
    sentenceEl.appendChild(document.createTextNode(item.after));

    optionsEl.textContent = "";
    item.options.forEach(function (label, idx) {
      var btn = document.createElement("button");
      btn.type = "button";
      btn.className = "option-pill";
      btn.textContent = label;
      btn.addEventListener("click", function () {
        handleChoice(idx);
      });
      optionsEl.appendChild(btn);
    });

    feedbackEl.hidden = true;
    feedbackEl.classList.remove("is-correct", "is-wrong");
  }

  function handleChoice(idx) {
    if (answered) {
      return;
    }
    answered = true;
    var item = QUESTIONS[currentIndex];
    var isCorrect = idx === item.answer;
    var buttons = optionsEl.querySelectorAll(".option-pill");
    buttons.forEach(function (btn, btnIdx) {
      btn.disabled = true;
      if (btnIdx === item.answer) {
        btn.classList.add("is-correct");
      } else if (btnIdx === idx && !isCorrect) {
        btn.classList.add("is-wrong");
      } else {
        btn.classList.add("is-muted");
      }
    });

    var blank = document.getElementById("demo-blank");
    if (blank) {
      blank.textContent = item.options[item.answer];
      blank.classList.add("is-filled");
    }

    feedbackTextEl.textContent = (isCorrect ? "Верно! " : "Не совсем. ") + item.tip;
    feedbackEl.classList.add(isCorrect ? "is-correct" : "is-wrong");
    feedbackEl.hidden = false;
    nextBtn.textContent = currentIndex === QUESTIONS.length - 1 ? "Сначала" : "Дальше";

    if (audioBtn && !audioBtn.classList.contains("is-playing")) {
      playCurrentAudio();
    }
  }

  if (audioBtn) {
    audioBtn.addEventListener("click", playCurrentAudio);
  }

  if (nextBtn) {
    nextBtn.addEventListener("click", function () {
      currentIndex = (currentIndex + 1) % QUESTIONS.length;
      renderQuestion();
    });
  }

  if (counterEl && optionsEl) {
    renderQuestion();
  }
})();
