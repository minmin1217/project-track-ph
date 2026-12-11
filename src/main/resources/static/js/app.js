/* ===================================================================
   Project Track PH — App JavaScript v2.0
   =================================================================== */

(function () {
  'use strict';

  /* ── Helpers ─────────────────────────────────────────────────── */
  const $ = (sel, ctx = document) => ctx.querySelector(sel);
  const $$ = (sel, ctx = document) => [...ctx.querySelectorAll(sel)];

  /* ── Active nav link ─────────────────────────────────────────── */
  function highlightActiveNav() {
    const path = window.location.pathname;
    $$('.nav-item[href]').forEach(link => {
      const href = link.getAttribute('href');
      if (!href) return;
      // Exact match or starts-with (for sub-pages) but avoid over-matching '/'
      const isActive =
        href !== '/' && path.startsWith(href) ||
        path === href;
      if (isActive) link.classList.add('active');
    });
  }

  /* ── Mobile sidebar toggle ───────────────────────────────────── */
  function setupMobileSidebar() {
    const toggle = $('#sidebar-toggle');
    const sidebar = $('#app-sidebar');
    const overlay = $('#sidebar-overlay');
    if (!toggle || !sidebar) return;

    function open() {
      sidebar.classList.add('open');
      if (overlay) overlay.classList.add('visible');
      document.body.style.overflow = 'hidden';
    }

    function close() {
      sidebar.classList.remove('open');
      if (overlay) overlay.classList.remove('visible');
      document.body.style.overflow = '';
    }

    toggle.addEventListener('click', () => {
      sidebar.classList.contains('open') ? close() : open();
    });

    if (overlay) overlay.addEventListener('click', close);

    // Close on Esc
    document.addEventListener('keydown', e => {
      if (e.key === 'Escape') close();
    });
  }

  /* ── Flash message auto-dismiss ──────────────────────────────── */
  function setupFlashMessages() {
    $$('.flash').forEach(flash => {
      // Auto-dismiss after 5 s
      const timeout = setTimeout(() => dismissFlash(flash), 5000);

      const closeBtn = flash.querySelector('.flash-close');
      if (closeBtn) {
        closeBtn.addEventListener('click', () => {
          clearTimeout(timeout);
          dismissFlash(flash);
        });
      }
    });
  }

  function dismissFlash(flash) {
    flash.style.transition = 'opacity .3s, transform .3s';
    flash.style.opacity = '0';
    flash.style.transform = 'translateY(-8px)';
    setTimeout(() => flash.remove(), 320);
  }

  /* ── File upload validation & feedback ───────────────────────── */
  function setupFileUpload() {
    const MAX_BYTES = 100 * 1024 * 1024; // 100 MB

    $$('input[type="file"]').forEach(input => {
      input.addEventListener('change', () => {
        const file = input.files?.[0];
        if (!file) return;

        // Size guard
        if (file.size > MAX_BYTES) {
          showFieldError(input, 'File exceeds the 100 MB system limit.');
          input.value = '';
          return;
        }

        clearFieldError(input);

        // Show filename hint
        let hint = input.parentElement?.querySelector('.file-hint');
        if (!hint) {
          hint = document.createElement('span');
          hint.className = 'file-hint muted';
          input.parentElement?.appendChild(hint);
        }
        hint.textContent = `${file.name} (${formatBytes(file.size)})`;
      });
    });

    // Drag-and-drop on upload boxes
    $$('.upload-box').forEach(box => {
      box.addEventListener('dragover', e => { e.preventDefault(); box.classList.add('drag-over'); });
      box.addEventListener('dragleave', () => box.classList.remove('drag-over'));
      box.addEventListener('drop', e => {
        e.preventDefault();
        box.classList.remove('drag-over');
        const fileInput = box.querySelector('input[type="file"]');
        if (fileInput && e.dataTransfer.files.length) {
          fileInput.files = e.dataTransfer.files;
          fileInput.dispatchEvent(new Event('change'));
        }
      });
    });
  }

  function formatBytes(bytes) {
    if (bytes < 1024) return bytes + ' B';
    if (bytes < 1048576) return (bytes / 1024).toFixed(1) + ' KB';
    return (bytes / 1048576).toFixed(1) + ' MB';
  }

  function showFieldError(input, msg) {
    clearFieldError(input);
    const err = document.createElement('span');
    err.className = 'field-error';
    err.textContent = msg;
    input.parentElement?.appendChild(err);
    input.style.borderColor = 'var(--danger)';
  }

  function clearFieldError(input) {
    input.parentElement?.querySelectorAll('.field-error').forEach(e => e.remove());
    input.style.borderColor = '';
  }

  /* ── Confirm destructive actions ─────────────────────────────── */
  function setupConfirmations() {
    $$('[data-confirm]').forEach(el => {
      el.addEventListener('click', e => {
        const msg = el.dataset.confirm || 'Are you sure?';
        if (!window.confirm(msg)) e.preventDefault();
      });
    });

    // Confirm on forms with data-confirm
    $$('form[data-confirm]').forEach(form => {
      form.addEventListener('submit', e => {
        const msg = form.dataset.confirm || 'Are you sure?';
        if (!window.confirm(msg)) e.preventDefault();
      });
    });
  }

  /* ── Search debounce (for live-search forms) ─────────────────── */
  function setupSearchDebounce() {
    const searchInputs = $$('.search-filter-bar input[type="search"], .search-filter-bar input[name="q"]');
    searchInputs.forEach(input => {
      let timer;
      input.addEventListener('input', () => {
        clearTimeout(timer);
        timer = setTimeout(() => {
          const form = input.closest('form');
          if (form && input.dataset.autosubmit === 'true') form.submit();
        }, 400);
      });
    });
  }

  /* ── Progress bar animation on load ─────────────────────────── */
  function animateProgressBars() {
    $$('.progress-fill[style]').forEach(fill => {
      const target = fill.style.width;
      fill.style.width = '0%';
      requestAnimationFrame(() => {
        setTimeout(() => { fill.style.width = target; }, 80);
      });
    });
  }

  /* ── Notification mark-all-read ──────────────────────────────── */
  function setupMarkAllRead() {
    const btn = $('#mark-all-read');
    if (!btn) return;
    btn.addEventListener('click', () => {
      btn.closest('form')?.submit();
    });
  }

  /* ── Tooltip via title attribute ─────────────────────────────── */
  function setupTooltips() {
    // Native browser tooltips via title are sufficient for now;
    // this hook is here for future enhancement.
  }

  /* ── Compliance table row class ──────────────────────────────── */
  function styleComplianceRows() {
    $$('tr[data-status]').forEach(row => {
      const s = row.dataset.status?.toLowerCase();
      if (s === 'overdue') row.classList.add('compliance-overdue');
      else if (s === 'pending') row.classList.add('compliance-pending');
    });
  }

  /* ── Date input — default today ──────────────────────────────── */
  function defaultDates() {
    const today = new Date().toISOString().split('T')[0];
    $$('input[type="date"][data-default-today]').forEach(inp => {
      if (!inp.value) inp.value = today;
    });
  }

  /* ── Audit search filter (client-side) ───────────────────────── */
  function setupAuditFilter() {
    const filterInput = $('#audit-filter');
    if (!filterInput) return;
    filterInput.addEventListener('input', () => {
      const q = filterInput.value.toLowerCase();
      $$('#audit-table tbody tr').forEach(row => {
        row.style.display = row.textContent.toLowerCase().includes(q) ? '' : 'none';
      });
    });
  }

  /* ── Searchable project type selector ────────────────────────── */
  function setupProjectPreset() {
    const preset = $('#project-preset');
    const presetId = $('#project-preset-id');
    const list = $('#project-preset-options');
    if (!preset || !presetId || !list) return;

    const options = [...list.options];
    const selectedOption = () => options.find(option => option.value === preset.value);
    const syncPreset = () => {
      const option = selectedOption();
      presetId.value = option?.dataset.presetId || '';
      if (!option || !presetId.value) return;
      const title = $('#project-title');
      const category = $('#project-category');
      const description = $('#project-description');
      if (title) title.value = option.dataset.title || '';
      if (category) category.value = option.dataset.category || '';
      if (description) description.value = option.dataset.description || '';
    };

    preset.addEventListener('input', () => {
      const option = selectedOption();
      presetId.value = option?.dataset.presetId || '';
    });
    preset.addEventListener('change', syncPreset);
    preset.closest('form')?.addEventListener('submit', () => {
      presetId.value = selectedOption()?.dataset.presetId || '';
    });
  }

  /* ── Notification tab filter ─────────────────────────────────── */
  function setupNotifTabs() {
    $$('.tab-item[data-filter]').forEach(tab => {
      tab.addEventListener('click', e => {
        e.preventDefault();
        $$('.tab-item').forEach(t => t.classList.remove('active'));
        tab.classList.add('active');

        const filter = tab.dataset.filter;
        $$('.notice').forEach(n => {
          if (filter === 'all') { n.style.display = ''; return; }
          if (filter === 'unread') { n.style.display = n.classList.contains('read') ? 'none' : ''; return; }
          const sev = n.dataset.severity?.toLowerCase() || '';
          n.style.display = sev === filter ? '' : 'none';
        });
      });
    });
  }

  /* ── Priority badge helper ───────────────────────────────────── */
  function colorPriorityBadges() {
    $$('[data-priority]').forEach(el => {
      const p = el.dataset.priority?.toUpperCase();
      const cls = { CRITICAL: 'priority-critical', HIGH: 'priority-high', NORMAL: 'priority-normal', LOW: 'priority-low' }[p] || 'priority-normal';
      el.className = `priority-badge ${cls}`;
    });
  }

  /* ── Init ────────────────────────────────────────────────────── */
  document.addEventListener('DOMContentLoaded', () => {
    highlightActiveNav();
    setupMobileSidebar();
    setupFlashMessages();
    setupFileUpload();
    setupConfirmations();
    setupSearchDebounce();
    animateProgressBars();
    setupMarkAllRead();
    setupTooltips();
    styleComplianceRows();
    defaultDates();
    setupAuditFilter();
    setupProjectPreset();
    setupNotifTabs();
    colorPriorityBadges();
  });
})();
