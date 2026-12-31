#!/usr/bin/env node
import { existsSync, readdirSync, readFileSync, statSync } from "node:fs";
import { isAbsolute, relative, resolve } from "node:path";

const siteArg = process.argv[2] || "site";
const root = resolve(process.cwd(), siteArg);
const errors = [];
const fail = (message) => errors.push(message);
const toPosix = (value) => value.replaceAll("\\", "/");

const requiredFiles = ["index.html", "zh/index.html", "styles.css", "favicon.svg"];
for (const file of requiredFiles) {
  const full = resolve(root, file);
  if (!existsSync(full) || !statSync(full).isFile()) {
    fail(`missing required file: ${siteArg}/${file}`);
  }
}

const collectPages = (dir) => {
  const pages = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    if (entry.name.startsWith(".")) continue;
    const full = resolve(dir, entry.name);
    if (entry.isDirectory()) {
      pages.push(...collectPages(full));
    } else if (entry.isFile() && entry.name.toLowerCase().endsWith(".html")) {
      pages.push(full);
    }
  }
  return pages;
};

if (errors.length === 0) {
  const css = readFileSync(resolve(root, "styles.css"), "utf8");
  const favicon = readFileSync(resolve(root, "favicon.svg"), "utf8");

  if ((css.match(/{/g) || []).length !== (css.match(/}/g) || []).length) {
    fail("styles.css has unbalanced braces");
  }
  if (!/<svg\b/i.test(favicon)) fail("favicon.svg must contain an <svg> root element");

  const pages = collectPages(root)
    .map((full) => ({
      full,
      file: toPosix(relative(root, full)),
      html: readFileSync(full, "utf8"),
      ids: new Set(),
    }))
    .sort((a, b) => a.file.localeCompare(b.file));

  for (const page of pages) {
    const { html, file } = page;
    if (!/^<!doctype html>/i.test(html.trimStart())) fail(`${file} must start with <!DOCTYPE html>`);
    if (!/<html\b[^>]*\blang=["'][^"']+["']/i.test(html)) fail(`${file} must declare <html lang="...">`);
    if (!/<meta\b[^>]*name=["']viewport["']/i.test(html)) fail(`${file} must include a viewport meta tag`);
    if (!/<title>[^<]+<\/title>/i.test(html)) fail(`${file} must include a non-empty <title>`);
    if (!/<main\b/i.test(html)) fail(`${file} must include a <main> element`);
    if (!/<h1\b/i.test(html)) fail(`${file} must include an <h1>`);

    // Keep the site dependency-free: no external script or stylesheet loading.
    for (const match of html.matchAll(/<script\b([^>]*)>/gi)) {
      if (/\bsrc=/i.test(match[1])) fail(`${file}: external or file script is not allowed: ${match[0]}`);
    }
    for (const match of html.matchAll(/<link\b[^>]*>/gi)) {
      const tag = match[0];
      const rel = tag.match(/\brel=["']([^"']+)["']/i)?.[1] || "";
      const href = tag.match(/\bhref=["']([^"']+)["']/i)?.[1];
      if (href && /^(https?:)?\/\//i.test(href) && rel.toLowerCase() === "stylesheet") {
        fail(`${file}: external stylesheet is not allowed: ${href}`);
      }
    }

    const idCounts = new Map();
    for (const match of html.matchAll(/\bid=["']([^"']+)["']/gi)) {
      idCounts.set(match[1], (idCounts.get(match[1]) || 0) + 1);
    }
    for (const [id, count] of idCounts) {
      if (count > 1) fail(`duplicate id in ${file}: #${id}`);
    }
    page.ids = new Set(idCounts.keys());
  }

  const pagesByPath = new Map(pages.map((page) => [page.full, page]));

  const checkReference = (rawValue, source, baseDir) => {
    const value = rawValue.trim();
    if (!value) return;
    if (value.startsWith("data:")) return;
    if (/^(https?:|mailto:|tel:)/i.test(value)) return;
    if (/^[a-z][a-z0-9+.-]*:/i.test(value)) {
      fail(`${source}: disallowed reference scheme: ${value}`);
      return;
    }
    if (value.startsWith("//")) {
      fail(`${source}: disallowed reference: ${value}`);
      return;
    }

    const hashIndex = value.indexOf("#");
    const rawFragment = hashIndex >= 0 ? value.slice(hashIndex + 1) : "";
    const beforeHash = hashIndex >= 0 ? value.slice(0, hashIndex) : value;
    const pathPart = beforeHash.split("?")[0];

    let fragment = "";
    if (hashIndex >= 0) {
      try {
        fragment = decodeURIComponent(rawFragment);
      } catch {
        fail(`${source}: invalid URL encoding in fragment: ${value}`);
        return;
      }
    }

    if (!pathPart) {
      const current = pages.find((page) => page.file === source);
      const ids = current?.ids ?? new Set();
      if (fragment && !ids.has(fragment)) {
        fail(`${source}: anchor target not found: #${fragment}`);
      }
      return;
    }

    if (pathPart.startsWith("/")) {
      fail(`${source}: root-absolute path breaks GitHub Pages project sites: ${value}`);
      return;
    }

    let decoded;
    try {
      decoded = decodeURIComponent(pathPart);
    } catch {
      fail(`${source}: invalid URL encoding in reference: ${value}`);
      return;
    }

    const target = resolve(baseDir, decoded);
    const rel = toPosix(relative(root, target));
    if (rel === "" || rel.startsWith("..") || isAbsolute(rel)) {
      fail(`${source}: reference escapes the site directory: ${value}`);
      return;
    }
    if (!existsSync(target) || !statSync(target).isFile()) {
      fail(`${source}: missing local reference: ${value} (expected ${siteArg}/${rel})`);
      return;
    }

    if (fragment) {
      const targetPage = pagesByPath.get(target);
      if (targetPage && !targetPage.ids.has(fragment)) {
        fail(`${source}: anchor target not found in ${targetPage.file}: ${value}`);
      }
    }
  };

  for (const page of pages) {
    const baseDir = resolve(page.full, "..");
    for (const match of page.html.matchAll(/\b(?:href|src|poster)=["']([^"']+)["']/gi)) {
      checkReference(match[1], page.file, baseDir);
    }
  }

  for (const match of css.matchAll(/url\(\s*["']?([^"')]+)["']?\s*\)/gi)) {
    checkReference(match[1], "styles.css", root);
  }
  for (const match of css.matchAll(/@import\s+(?:url\()?["']([^"']+)["']/gi)) {
    checkReference(match[1], "styles.css", root);
  }

  if (errors.length === 0) {
    console.log(`Website check passed for ${siteArg}/ (${pages.length} HTML pages: ${pages.map((page) => page.file).join(", ")}).`);
    console.log("Required files, local references, anchor targets and relative GitHub Pages paths are valid.");
  }
}

if (errors.length > 0) {
  console.error(`Site validation failed with ${errors.length} error(s):`);
  for (const error of errors) console.error(` - ${error}`);
  process.exit(1);
}
