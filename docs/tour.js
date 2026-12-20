(function () {
  const SCENES = [
    {
      id: 'splash',
      label: 'Welcome',
      durationMs: 6500,
      voice: {
        tl: 'Welcome sa Obito Marketplace! Ang official fishing gear store app na may smooth na animation agad pagbukas mo.',
        en: 'Welcome to Obito Marketplace! Your official fishing gear store app with smooth animations from the very first tap.'
      },
      caption: {
        tl: 'Pagbukas palang ng app — smooth welcome animation agad!',
        en: 'Smooth animated welcome splash the moment you open the app!'
      },
      heading: {
        tl: 'Animated Welcome Splash',
        en: 'Animated Welcome Splash'
      },
      desc: {
        tl: 'Umiikot na halo rings, bouncy Obito logo, at mabilis na tap-to-skip entrance sa bawat pagbukas.',
        en: 'Spinning halo rings, bouncy Obito logo, and instant tap-to-skip entrance on every launch.'
      }
    },
    {
      id: 'shop',
      label: 'Shop Drops',
      durationMs: 7000,
      voice: {
        tl: 'Sa Shop tab, makikita mo agad ang mga legit na rods, reels, lures, at tackle drops mula mismo sa official Obito store.',
        en: 'In the Shop tab, browse verified rods, reels, lures, and tackle drops straight from the official Obito store.'
      },
      caption: {
        tl: 'Verified single-seller gear drops na may search at sort chips.',
        en: 'Verified single-seller gear drops with live search and sort filters.'
      },
      heading: {
        tl: 'Live Official Fishing Catalog',
        en: 'Live Official Fishing Catalog'
      },
      desc: {
        tl: 'May live announcement banner, category filters, price sort, at animated product cards.',
        en: 'Live announcement banner, category filters, price sorting, and smooth animated product cards.'
      }
    },
    {
      id: 'ai',
      label: 'Obito AI',
      durationMs: 7500,
      voice: {
        tl: 'Hindi sigurado kung anong gear ang bibilhin? I-tap lang ang Ask AI button para makausap ang Obito AI assistant na marunong mag-Taglish!',
        en: 'Not sure what gear to pick? Tap Ask AI to chat with Obito AI — grounded in live store items and Taglish-friendly!'
      },
      caption: {
        tl: 'Built-in Obito AI assistant — may product card recommendations!',
        en: 'Built-in Obito AI assistant with clickable product recommendations!'
      },
      heading: {
        tl: 'Obito AI Gear Assistant',
        en: 'Obito AI Gear Assistant'
      },
      desc: {
        tl: 'Naka-base sa totoong stock ng store para sa rod, reel, lure, at starter combo tips.',
        en: 'Grounded in real store stock for rod, reel, lure, and starter combo advice.'
      }
    },
    {
      id: 'checkout',
      label: 'GCash QR',
      durationMs: 7000,
      voice: {
        tl: 'Mabilis ang checkout! Pwede kang magbayad via Cash on Delivery, Bank Transfer, o mag-scan ng GCash QR na may auto-approval.',
        en: 'Checkout is super fast! Pay with Cash on Delivery, Bank Transfer, or scan GCash QR for instant auto-approval.'
      },
      caption: {
        tl: 'GCash QR checkout na may Ref. No., COD, at Bank Transfer.',
        en: 'GCash QR checkout with Reference No., COD, and Bank Transfer.'
      },
      heading: {
        tl: 'Fast GCash QR & COD Checkout',
        en: 'Fast GCash QR & COD Checkout'
      },
      desc: {
        tl: 'Libreng shipping sa orders ₱2,500 pataas at automatic na naka-sync ang cart mo sa cloud.',
        en: 'Free shipping on orders ₱2,500+ with automatic cloud-synced cart across devices.'
      }
    },
    {
      id: 'orders',
      label: 'Live Carts',
      durationMs: 7000,
      voice: {
        tl: 'Real-time ang order tracking mula pending hanggang delivery — at kita agad ng owner kung sino ang nag-add to cart sa malalayo!',
        en: 'Track orders live from pending to delivery — and the store owner can even see buyer carts in real time!'
      },
      caption: {
        tl: 'Live order tracking at real-time buyer cart monitor para sa owner.',
        en: 'Live order tracking plus real-time buyer cart monitor for the owner.'
      },
      heading: {
        tl: 'Real-Time Orders & Live Carts',
        en: 'Real-Time Orders & Live Carts'
      },
      desc: {
        tl: 'May status timeline ang buyer at instant add-to-cart alert naman ang store owner.',
        en: 'Buyers track every delivery step while the owner sees incoming carts instantly.'
      }
    },
    {
      id: 'finale',
      label: 'Download',
      durationMs: 6500,
      voice: {
        tl: 'I-download na ang libreng Obito Marketplace version 1.4 APK dito sa website at simulan na ang next big catch mo!',
        en: 'Download the free Obito Marketplace version 1.4 APK right here and gear up for your next big catch!'
      },
      caption: {
        tl: 'Free direct .APK download · Version 1.4 · Ready to install!',
        en: 'Free direct .APK download · Version 1.4 · Ready to install!'
      },
      heading: {
        tl: 'Ready to Fish with v1.4?',
        en: 'Ready to Fish with v1.4?'
      },
      desc: {
        tl: 'Direktang install sa Android phone mo — walang app store at walang kailangan i-unzip.',
        en: 'Direct Android install — no app store required and no unzipping needed.'
      }
    }
  ];

  const stage = document.getElementById('tour-stage');
  if (!stage) return;

  const sceneEls = Array.from(document.querySelectorAll('.tour-scene'));
  const segmentButtons = Array.from(document.querySelectorAll('.tour-seg-btn'));
  const playOverlayBtn = document.getElementById('tour-play-overlay');
  const playToggleBtn = document.getElementById('tour-play-toggle');
  const prevBtn = document.getElementById('tour-prev-btn');
  const nextBtn = document.getElementById('tour-next-btn');
  const muteBtn = document.getElementById('tour-mute-btn');
  const langBtns = Array.from(document.querySelectorAll('.tour-lang-btn'));
  const captionEl = document.getElementById('tour-caption');
  const headingEl = document.getElementById('tour-scene-title');
  const descEl = document.getElementById('tour-scene-desc');
  const counterEl = document.getElementById('tour-scene-counter');
  const waveEl = document.getElementById('tour-voice-wave');
  const playIconSvg = document.getElementById('tour-play-icon');
  const playLabelEl = document.getElementById('tour-play-label');
  const muteIconSvg = document.getElementById('tour-mute-icon');
  const muteLabelEl = document.getElementById('tour-mute-label');
  const replayBtn = document.getElementById('tour-replay-btn');
  const voiceStatusEl = document.getElementById('tour-voice-status');

  const supportsSpeech = 'speechSynthesis' in window && typeof SpeechSynthesisUtterance !== 'undefined';

  let currentIndex = 0;
  let isPlaying = false;
  let isMuted = false;
  let lang = 'tl';
  let progressTimer = null;
  let sceneStartTime = 0;
  let sceneDurationMs = SCENES[0].durationMs;
  let speechEnded = false;
  let minTimePassed = false;
  let activeUtterance = null;
  let isCompleted = false;

  const ICON_PLAY = '<polygon points="6 4 20 12 6 20 6 4"></polygon>';
  const ICON_PAUSE = '<rect x="6" y="4" width="4" height="16" rx="1"></rect><rect x="14" y="4" width="4" height="16" rx="1"></rect>';
  const ICON_VOL_ON = '<polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"></polygon><path d="M15.54 8.46a5 5 0 0 1 0 7.07"></path><path d="M19.07 4.93a10 10 0 0 1 0 14.14"></path>';
  const ICON_VOL_OFF = '<polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"></polygon><line x1="23" y1="9" x2="17" y2="15"></line><line x1="17" y1="9" x2="23" y2="15"></line>';

  function pickVoice(targetLang) {
    if (!supportsSpeech) return null;
    const voices = window.speechSynthesis.getVoices();
    if (!voices || voices.length === 0) return null;

    if (targetLang === 'tl') {
      const exactFil = voices.find((v) => /^(fil|tl)(-|$)/i.test(v.lang));
      if (exactFil) return exactFil;
      const phVoice = voices.find((v) => /(-PH|_PH|philippines|filipino|tagalog)/i.test(v.lang + ' ' + v.name));
      if (phVoice) return phVoice;
    }

    const enPh = voices.find((v) => /en[-_]ph/i.test(v.lang));
    if (enPh) return enPh;
    const enNatural = voices.find((v) => /^en/i.test(v.lang) && /(google|natural|enhanced|female|samantha|aria)/i.test(v.name));
    if (enNatural) return enNatural;
    return voices.find((v) => /^en/i.test(v.lang)) || voices[0];
  }

  function stopSpeech() {
    if (supportsSpeech) {
      try {
        window.speechSynthesis.cancel();
      } catch (e) {}
    }
    activeUtterance = null;
    if (waveEl) waveEl.classList.remove('speaking');
  }

  function clearTimer() {
    if (progressTimer) {
      cancelAnimationFrame(progressTimer);
      progressTimer = null;
    }
  }

  function setSegmentFill(idx, ratio) {
    const btn = segmentButtons[idx];
    if (!btn) return;
    const fill = btn.querySelector('.tour-seg-fill');
    if (fill) {
      fill.style.width = Math.max(0, Math.min(100, ratio * 100)).toFixed(1) + '%';
    }
  }

  function renderSceneInfo() {
    const scene = SCENES[currentIndex];
    sceneEls.forEach((el, i) => {
      const active = i === currentIndex;
      el.classList.toggle('is-active', active);
      el.setAttribute('aria-hidden', active ? 'false' : 'true');
    });

    segmentButtons.forEach((btn, i) => {
      btn.classList.toggle('is-active', i === currentIndex);
      btn.classList.toggle('is-done', i < currentIndex);
      if (i < currentIndex) setSegmentFill(i, 1);
      else if (i > currentIndex) setSegmentFill(i, 0);
    });

    if (captionEl) captionEl.textContent = scene.caption[lang];
    if (headingEl) headingEl.textContent = scene.heading[lang];
    if (descEl) descEl.textContent = scene.desc[lang];
    if (counterEl) counterEl.textContent = `${currentIndex + 1} / ${SCENES.length}`;

    // Re-trigger animations cleanly on active scene
    const activeEl = sceneEls[currentIndex];
    if (activeEl) {
      activeEl.classList.remove('anim-run');
      void activeEl.offsetWidth;
      activeEl.classList.add('anim-run');
    }
  }

  function updateControlsUI() {
    stage.classList.toggle('is-playing', isPlaying);
    stage.classList.toggle('is-completed', isCompleted);

    if (playIconSvg) playIconSvg.innerHTML = isPlaying ? ICON_PAUSE : ICON_PLAY;
    if (playLabelEl) {
      if (isPlaying) playLabelEl.textContent = 'Pause';
      else if (isCompleted) playLabelEl.textContent = 'Replay';
      else playLabelEl.textContent = 'Play';
    }

    if (playOverlayBtn) {
      const showOverlay = !isPlaying;
      playOverlayBtn.classList.toggle('hidden', !showOverlay);
      const overlayLabel = playOverlayBtn.querySelector('.tour-play-label-big');
      if (overlayLabel) {
        overlayLabel.textContent = isCompleted
          ? (lang === 'tl' ? 'I-play Ulit ang Tour' : 'Replay App Tour')
          : (lang === 'tl' ? 'I-play na may Voice' : 'Play with Voice');
      }
    }

    if (muteIconSvg) muteIconSvg.innerHTML = isMuted ? ICON_VOL_OFF : ICON_VOL_ON;
    if (muteLabelEl) muteLabelEl.textContent = isMuted ? 'Muted' : 'Voice On';
    if (muteBtn) muteBtn.setAttribute('aria-pressed', isMuted ? 'true' : 'false');

    langBtns.forEach((btn) => {
      const active = btn.dataset.lang === lang;
      btn.classList.toggle('is-active', active);
      btn.setAttribute('aria-pressed', active ? 'true' : 'false');
    });

    if (voiceStatusEl) {
      if (!supportsSpeech) {
        voiceStatusEl.textContent = 'Visual captions mode (voice unsupported on this browser)';
      } else if (isMuted) {
        voiceStatusEl.textContent = 'Voice muted · Live subtitles active';
      } else {
        const picked = pickVoice(lang);
        voiceStatusEl.textContent = lang === 'tl'
          ? (picked && /^(fil|tl)/i.test(picked.lang) ? 'Taglish Voice Ready' : 'Voice Narration Active')
          : 'English Voice Narration Active';
      }
    }
  }

  function advanceIfReady() {
    if (!isPlaying) return;
    if (speechEnded && minTimePassed) {
      if (currentIndex < SCENES.length - 1) {
        goToScene(currentIndex + 1, true);
      } else {
        setSegmentFill(currentIndex, 1);
        isPlaying = false;
        isCompleted = true;
        clearTimer();
        stopSpeech();
        updateControlsUI();
      }
    }
  }

  function speakCurrentScene() {
    stopSpeech();
    if (!isPlaying || isMuted || !supportsSpeech) {
      speechEnded = true;
      return;
    }

    const scene = SCENES[currentIndex];
    const utterance = new SpeechSynthesisUtterance(scene.voice[lang]);
    const voice = pickVoice(lang);
    if (voice) {
      utterance.voice = voice;
      utterance.lang = voice.lang;
    } else {
      utterance.lang = lang === 'tl' ? 'fil-PH' : 'en-PH';
    }
    utterance.rate = lang === 'tl' ? 1.0 : 0.98;
    utterance.pitch = 1.02;

    speechEnded = false;
    activeUtterance = utterance;

    utterance.onstart = () => {
      if (activeUtterance !== utterance || !isPlaying) return;
      if (waveEl) waveEl.classList.add('speaking');
    };

    const finishSpeech = () => {
      if (activeUtterance !== utterance) return;
      if (waveEl) waveEl.classList.remove('speaking');
      speechEnded = true;
      advanceIfReady();
    };

    utterance.onend = finishSpeech;
    utterance.onerror = finishSpeech;

    try {
      window.speechSynthesis.speak(utterance);
    } catch (e) {
      finishSpeech();
    }
  }

  function startProgressLoop() {
    clearTimer();
    sceneStartTime = performance.now();
    sceneDurationMs = SCENES[currentIndex].durationMs;
    minTimePassed = false;

    const tick = (now) => {
      if (!isPlaying) return;
      const elapsed = now - sceneStartTime;
      const ratio = Math.min(1, elapsed / sceneDurationMs);
      setSegmentFill(currentIndex, ratio);

      if (elapsed >= sceneDurationMs) {
        minTimePassed = true;
        advanceIfReady();
        // Safety fallback if browser speech never fires onend
        if (elapsed >= sceneDurationMs + 5500) {
          speechEnded = true;
          advanceIfReady();
          return;
        }
      }
      progressTimer = requestAnimationFrame(tick);
    };

    progressTimer = requestAnimationFrame(tick);
  }

  function goToScene(index, shouldPlay) {
    currentIndex = Math.max(0, Math.min(SCENES.length - 1, index));
    isCompleted = false;
    clearTimer();
    stopSpeech();
    renderSceneInfo();

    if (shouldPlay) {
      isPlaying = true;
      speechEnded = isMuted || !supportsSpeech;
      startProgressLoop();
      speakCurrentScene();
    } else {
      isPlaying = false;
      setSegmentFill(currentIndex, 0);
    }
    updateControlsUI();
  }

  function togglePlay() {
    if (isPlaying) {
      isPlaying = false;
      clearTimer();
      stopSpeech();
      updateControlsUI();
      return;
    }

    if (isCompleted) {
      goToScene(0, true);
    } else {
      goToScene(currentIndex, true);
    }
  }

  if (playOverlayBtn) playOverlayBtn.addEventListener('click', togglePlay);
  if (playToggleBtn) playToggleBtn.addEventListener('click', togglePlay);
  if (replayBtn) replayBtn.addEventListener('click', () => goToScene(0, true));

  if (prevBtn) {
    prevBtn.addEventListener('click', () => {
      const nextIdx = currentIndex === 0 ? SCENES.length - 1 : currentIndex - 1;
      goToScene(nextIdx, isPlaying);
    });
  }

  if (nextBtn) {
    nextBtn.addEventListener('click', () => {
      const nextIdx = currentIndex === SCENES.length - 1 ? 0 : currentIndex + 1;
      goToScene(nextIdx, isPlaying);
    });
  }

  segmentButtons.forEach((btn, idx) => {
    btn.addEventListener('click', () => goToScene(idx, isPlaying));
  });

  if (muteBtn) {
    muteBtn.addEventListener('click', () => {
      isMuted = !isMuted;
      if (isMuted) {
        stopSpeech();
        speechEnded = true;
      } else if (isPlaying) {
        speakCurrentScene();
      }
      updateControlsUI();
    });
  }

  langBtns.forEach((btn) => {
    btn.addEventListener('click', () => {
      const chosen = btn.dataset.lang === 'en' ? 'en' : 'tl';
      if (chosen === lang) return;
      lang = chosen;
      renderSceneInfo();
      if (isPlaying && !isMuted) {
        speakCurrentScene();
      }
      updateControlsUI();
    });
  });

  document.addEventListener('visibilitychange', () => {
    if (document.hidden && isPlaying) {
      isPlaying = false;
      clearTimer();
      stopSpeech();
      updateControlsUI();
    }
  });

  if (supportsSpeech && typeof window.speechSynthesis.onvoiceschanged !== 'undefined') {
    window.speechSynthesis.onvoiceschanged = updateControlsUI;
  }

  // Smooth scroll-reveal animation across the website
  const revealItems = Array.from(document.querySelectorAll('.gear-card, .feature-card, .step-card, .cta-banner'));
  if ('IntersectionObserver' in window) {
    revealItems.forEach((el) => el.classList.add('reveal-ready'));
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-revealed');
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.14 }
    );
    revealItems.forEach((el) => observer.observe(el));
  }

  // Initialize Scene 1 paused & ready
  renderSceneInfo();
  updateControlsUI();
})();
