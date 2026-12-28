/*
 * Injected at document start into every m.youtube.com page.
 * The selectors and skip button rules come from adblock/selectors.json, which
 * Rust puts on window.__YT_ADBLOCK_RULES__ before this script runs.
 * Everything here also runs again when YouTube changes the page in place.
 */
(function () {
  'use strict';

  if (window.__ytAdblockActive) return;
  window.__ytAdblockActive = true;

  var RULES = window.__YT_ADBLOCK_RULES__ || {};
  var hideSelectors = RULES.hideSelectors || [];
  var skipButtons = RULES.skipButtons || [];

  // Only touch YouTube pages. This script is also loaded into any page the
  // WebView opens, for example an account sign-in page.
  if (!/(^|\.)youtube\.com$/i.test(location.hostname)) return;

  var observer = null;
  var sweeping = false;
  var sweepTimer = null;
  var mutedBeforeAd = null;

  function addHideStyle() {
    if (document.getElementById('ytadblock-style')) return;
    var host = document.head || document.documentElement;
    if (!host) return;
    var style = document.createElement('style');
    style.id = 'ytadblock-style';
    var css = [];
    for (var i = 0; i < hideSelectors.length; i++) {
      // An invalid selector must not stop the other selectors from loading.
      css.push(hideSelectors[i] + '{display:none !important;}');
    }
    style.textContent = css.join('\n');
    host.appendChild(style);
  }

  function hideAdBoxes() {
    for (var i = 0; i < hideSelectors.length; i++) {
      var nodes;
      try {
        nodes = document.querySelectorAll(hideSelectors[i]);
      } catch (e) {
        continue;
      }
      for (var j = 0; j < nodes.length; j++) {
        var el = nodes[j];
        if (el.getAttribute('data-ytadblock-hidden') === '1') continue;
        el.setAttribute('data-ytadblock-hidden', '1');
        el.style.setProperty('display', 'none', 'important');
      }
    }
  }

  function clickSkipButtons() {
    for (var i = 0; i < skipButtons.length; i++) {
      var buttons;
      try {
        buttons = document.querySelectorAll(skipButtons[i]);
      } catch (e) {
        continue;
      }
      for (var j = 0; j < buttons.length; j++) {
        var btn = buttons[j];
        if (!btn || btn.disabled) continue;
        if (btn.getAttribute('aria-disabled') === 'true') continue;
        try {
          btn.click();
        } catch (e) {
          /* ignore */
        }
      }
    }
  }

  function adIsPlaying() {
    return !!document.querySelector(
      '.html5-video-player.ad-showing, ' +
      '.ytp-ad-player-overlay, ' +
      '.ytp-ad-player-overlay-layout, ' +
      '.ytp-ad-module .ytp-ad-progress, ' +
      '.ytp-ad-text-overlay'
    );
  }

  function skipVideoAd() {
    if (!adIsPlaying()) return;

    clickSkipButtons();

    var videos = document.querySelectorAll('video');
    for (var i = 0; i < videos.length; i++) {
      var video = videos[i];
      try {
        if (mutedBeforeAd === null) mutedBeforeAd = video.muted;
        video.muted = true;
        // Move the ad to its end. YouTube then starts the real video.
        if (isFinite(video.duration) && video.duration > 0.5 &&
            video.currentTime < video.duration - 0.25) {
          video.currentTime = video.duration;
        }
      } catch (e) {
        /* ignore */
      }
    }

    clickSkipButtons();
  }

  function restoreSoundAfterAd() {
    if (mutedBeforeAd === null || adIsPlaying()) return;
    var video = document.querySelector('video');
    if (video) {
      try {
        video.muted = mutedBeforeAd;
      } catch (e) {
        /* ignore */
      }
    }
    mutedBeforeAd = null;
  }

  function sweep() {
    if (sweeping) return;
    sweeping = true;
    try {
      addHideStyle();
      hideAdBoxes();
      skipVideoAd();
      restoreSoundAfterAd();
    } catch (e) {
      /* never let a page change break the player */
    } finally {
      sweeping = false;
    }
  }

  function schedule(delay) {
    if (sweepTimer !== null) return;
    sweepTimer = setTimeout(function () {
      sweepTimer = null;
      sweep();
    }, typeof delay === 'number' ? delay : 120);
  }

  function observePage() {
    if (observer) {
      try { observer.disconnect(); } catch (e) { /* ignore */ }
    }
    var target = document.documentElement || document;
    try {
      observer = new MutationObserver(function () {
        if (!sweeping) schedule(120);
      });
      observer.observe(target, { childList: true, subtree: true });
    } catch (e) {
      observer = null;
    }
  }

  // YouTube is a single page app. It changes the URL with the History API and
  // fires its own navigation events without loading a new document.
  function hookHistory() {
    if (history.__ytAdblockHooked) return;
    try {
      history.__ytAdblockHooked = true;
      ['pushState', 'replaceState'].forEach(function (name) {
        var original = history[name];
        if (typeof original !== 'function') return;
        history[name] = function () {
          var result = original.apply(this, arguments);
          schedule(60);
          return result;
        };
      });
    } catch (e) {
      /* ignore */
    }
  }

  var NAV_EVENTS = [
    'yt-navigate-finish',
    'yt-navigate-start',
    'yt-page-data-updated',
    'yt-player-updated',
    'popstate',
    'hashchange',
    'pageshow'
  ];

  function onNavigate() {
    schedule(60);
  }

  function start() {
    addHideStyle();
    hookHistory();
    observePage();
    for (var i = 0; i < NAV_EVENTS.length; i++) {
      window.addEventListener(NAV_EVENTS[i], onNavigate, true);
    }
    sweep();
    // YouTube toggles the ad state by changing classes, not by adding nodes.
    // A light timer catches those changes.
    setInterval(sweep, 750);
  }

  start();

  // At document start the page head may not exist yet.
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function () {
      addHideStyle();
      observePage();
      sweep();
    }, { once: true });
  }
})();
