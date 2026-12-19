(() => {
  const TEMPLATES = {
    standard: {
      name: "Standard Detailed",
      subject: "[SMS] From {sender} — {rule}",
      body: [
        "Forwarded SMS via RelaySMS",
        "────────────────────────────────",
        "From:    {sender}",
        "Time:    {timestamp}",
        "Rule:    {rule}",
        "Matched: {keywords}",
        "────────────────────────────────",
        "",
        "{body}",
      ].join("\n"),
      isJson: false,
    },
    compact: {
      name: "Compact",
      subject: "SMS from {sender}",
      body: "{body}\n\n— {sender} ({date} {time})",
      isJson: false,
    },
    otp: {
      name: "OTP / Verification",
      subject: "[OTP] Code from {sender}",
      body: "Sender: {sender}\nReceived: {time} ({date})\n\n{body}",
      isJson: false,
    },
    json: {
      name: "JSON Payload",
      subject: "[SMS-JSON] {sender}",
      body: [
        "{",
        '  "sender": "{sender}",',
        '  "rule": "{rule}",',
        '  "keywords": "{keywords}",',
        '  "timestamp": "{timestamp}",',
        '  "body": "{body}"',
        "}",
      ].join("\n"),
      isJson: true,
    },
  };

  const SAMPLES = {
    otp: {
      sender: "ACME-BANK",
      rule: "Bank OTP Alerts",
      keywords: "OTP, code",
      date: "Dec 19, 2026",
      time: "14:05:30",
      timestamp: "Sat, Dec 19, 2026 • 14:05:30 UTC",
      body: 'Your verification code is 482910.\nDo not share this "one-time" code with anyone.',
    },
    delivery: {
      sender: "+15550199",
      rule: "Package Updates",
      keywords: "delivered",
      date: "Dec 19, 2026",
      time: "16:22:11",
      timestamp: "Sat, Dec 19, 2026 • 16:22:11 UTC",
      body: "Your package #4418 was delivered to your front porch at 4:21 PM.",
    },
  };

  const SMTP_PRESETS = {
    gmail: {
      host: "smtp.gmail.com",
      port: "465 / 587",
      security: "SSL/TLS or STARTTLS",
      note: "Turn on 2-Step Verification and use a 16-character Gmail App Password.",
    },
    outlook: {
      host: "smtp.office365.com",
      port: "587",
      security: "STARTTLS",
      note: "Make sure Authenticated SMTP is enabled for the mailbox.",
    },
    custom: {
      host: "mail.yourdomain.com",
      port: "465",
      security: "SSL/TLS",
      note: "Strict TLS certificate hostname verification is enabled automatically.",
    },
  };

  function escapeJson(value) {
    return value
      .replace(/\\/g, "\\\\")
      .replace(/"/g, '\\"')
      .replace(/\r/g, "\\r")
      .replace(/\n/g, "\\n")
      .replace(/\t/g, "\\t");
  }

  function renderTemplate(template, sample, asJson) {
    const clean = (val) => (asJson ? escapeJson(val) : val);
    return template
      .replaceAll("{sender}", clean(sample.sender))
      .replaceAll("{body}", clean(sample.body))
      .replaceAll("{rule}", clean(sample.rule))
      .replaceAll("{keywords}", clean(sample.keywords))
      .replaceAll("{date}", clean(sample.date))
      .replaceAll("{time}", clean(sample.time))
      .replaceAll("{timestamp}", clean(sample.timestamp));
  }

  // Mobile navigation drawer
  const menuToggle = document.querySelector(".menu-toggle");
  const mobileDrawer = document.getElementById("mobile-drawer");
  if (menuToggle && mobileDrawer) {
    menuToggle.addEventListener("click", () => {
      const open = mobileDrawer.classList.toggle("open");
      menuToggle.setAttribute("aria-expanded", String(open));
    });
    mobileDrawer.querySelectorAll("a").forEach((link) => {
      link.addEventListener("click", () => {
        mobileDrawer.classList.remove("open");
        menuToggle.setAttribute("aria-expanded", "false");
      });
    });
  }

  // Live Template Previewer
  let activeTemplate = "standard";
  let activeSample = "otp";

  const rawEl = document.getElementById("template-raw");
  const subjectEl = document.getElementById("rendered-subject");
  const bodyEl = document.getElementById("rendered-body");
  const templateTabs = document.querySelectorAll("[data-template]");
  const sampleButtons = document.querySelectorAll("[data-sample]");

  function updatePreview() {
    const tpl = TEMPLATES[activeTemplate];
    const sample = SAMPLES[activeSample];
    if (!tpl || !sample || !rawEl || !subjectEl || !bodyEl) return;

    rawEl.textContent = `Subject: ${tpl.subject}\n\n${tpl.body}`;
    subjectEl.textContent = renderTemplate(tpl.subject, sample, false);
    bodyEl.textContent = renderTemplate(tpl.body, sample, tpl.isJson);
  }

  templateTabs.forEach((btn) => {
    btn.addEventListener("click", () => {
      activeTemplate = btn.dataset.template;
      templateTabs.forEach((t) =>
        t.setAttribute("aria-selected", String(t === btn)),
      );
      updatePreview();
    });
  });

  sampleButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      activeSample = btn.dataset.sample;
      sampleButtons.forEach((s) => s.classList.toggle("active", s === btn));
      updatePreview();
    });
  });

  updatePreview();

  // SMTP Preset Switcher
  const presetBtns = document.querySelectorAll("[data-preset]");
  const hostEl = document.getElementById("preset-host");
  const portEl = document.getElementById("preset-port");
  const secEl = document.getElementById("preset-security");
  const noteEl = document.getElementById("preset-note");

  presetBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const preset = SMTP_PRESETS[btn.dataset.preset];
      if (!preset) return;
      presetBtns.forEach((b) =>
        b.setAttribute("aria-selected", String(b === btn)),
      );
      if (hostEl) hostEl.textContent = preset.host;
      if (portEl) portEl.textContent = preset.port;
      if (secEl) secEl.textContent = preset.security;
      if (noteEl) noteEl.textContent = preset.note;
    });
  });

  // Copy helpers
  async function copyText(text, button, defaultLabel) {
    try {
      await navigator.clipboard.writeText(text);
    } catch {
      const area = document.createElement("textarea");
      area.value = text;
      area.style.position = "fixed";
      area.style.opacity = "0";
      document.body.appendChild(area);
      area.select();
      document.execCommand("copy");
      document.body.removeChild(area);
    }
    button.classList.add("copied");
    const labelSpan = button.querySelector("span");
    if (labelSpan) labelSpan.textContent = "Copied!";
    window.setTimeout(() => {
      button.classList.remove("copied");
      if (labelSpan) labelSpan.textContent = defaultLabel;
    }, 1800);
  }

  const copyTemplateBtn = document.getElementById("copy-template-btn");
  if (copyTemplateBtn) {
    copyTemplateBtn.addEventListener("click", () => {
      const tpl = TEMPLATES[activeTemplate];
      if (!tpl) return;
      copyText(tpl.body, copyTemplateBtn, "Copy");
    });
  }

  const copyRepoBtn = document.getElementById("copy-repo-btn");
  if (copyRepoBtn) {
    copyRepoBtn.addEventListener("click", () => {
      copyText("YOUR_USERNAME/relaysms", copyRepoBtn, "Copy Format");
    });
  }

  // Reveal on scroll
  const revealItems = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window && revealItems.length) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12 },
    );
    revealItems.forEach((el) => observer.observe(el));
  } else {
    revealItems.forEach((el) => el.classList.add("is-visible"));
  }
})();
