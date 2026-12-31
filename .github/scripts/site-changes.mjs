#!/usr/bin/env node
import { appendFileSync, readFileSync } from "node:fs";

const args = process.argv.slice(2);
const force = args.includes("--force");
const fileArg = args.find((arg) => !arg.startsWith("--"));

// Whitelist of paths that belong to the static website workflow.
const whitelist = [
  /^site\//,
  /^\.github\/workflows\/site\.yml$/,
  /^\.github\/scripts\/check-site\.mjs$/,
  /^\.github\/scripts\/site-changes\.mjs$/,
];

if (!force && !fileArg) {
  console.error("Usage: node site-changes.mjs <changed-files.txt> | --force");
  process.exit(1);
}

const changedFiles = force
  ? []
  : readFileSync(fileArg, "utf8")
      .split(/\r?\n/)
      .map((line) => line.trim())
      .filter(Boolean);

const whitelisted = changedFiles.filter((file) => whitelist.some((pattern) => pattern.test(file)));
const siteChanged = force || changedFiles.some((file) => file.startsWith("site/"));
const checkNeeded = force || whitelisted.length > 0;

const outputs = {
  site: String(siteChanged),
  check: String(checkNeeded),
};

if (process.env.GITHUB_OUTPUT) {
  appendFileSync(
    process.env.GITHUB_OUTPUT,
    Object.entries(outputs)
      .map(([key, value]) => `${key}=${value}`)
      .join("\n") + "\n",
  );
}

console.log(
  JSON.stringify(
    {
      event: process.env.GITHUB_EVENT_NAME || "local",
      changed_files: changedFiles.length,
      whitelisted,
      site_changed: siteChanged,
      check: checkNeeded,
    },
    null,
    2,
  ),
);
