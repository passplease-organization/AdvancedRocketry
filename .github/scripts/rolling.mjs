import { spawnSync } from 'node:child_process';

export const isRolling = tag => tag === 'beta' || tag === 'release';
export const permanentTag = (version, channel) => (channel === 'release' ? 'v' : 'beta-') + version;

// gh supplies authentication via GH_TOKEN. Never pass credentials as command arguments.
export function api(path, method = 'GET', payload) {
  const args = ['api', 'repos/' + process.env.GITHUB_REPOSITORY + '/' + path, '--method', method];
  if (payload) args.push('--input', '-');
  const result = spawnSync('gh', args, {
    encoding: 'utf8', input: JSON.stringify(payload), maxBuffer: 16 * 1024 * 1024
  });
  if (result.error) throw result.error;
  if (result.status !== 0) {
    if (path.startsWith('releases/tags/') && /HTTP 404/.test(result.stderr)) return null;
    throw new Error('GitHub API failed for ' + method + ' ' + path + ' ' + result.stderr.trim());
  }
  return result.stdout.trim() ? JSON.parse(result.stdout) : null;
}

// Keep each published release addressable, even when a version number is reused.
export function releaseTag(base, releaseId, sha, call = api) {
  const ref = call('git/matching-refs/tags/' + base).find(r => r.ref === 'refs/tags/' + base);
  if (!ref) return base;
  const previous = call('releases/tags/' + base);
  return ref.object.sha !== sha || (previous && previous.id !== releaseId) ? base + '-r' + releaseId : base;
}

export function archive(entry, tag, sha, call = api) {
  if (!isRolling(entry) || !/^[0-9a-f]{40}$/.test(sha)) throw new Error('Invalid rolling release target');
  const lookup = name => call('git/matching-refs/tags/' + name).find(r => r.ref === 'refs/tags/' + name)?.object;
  const current = lookup(entry);
  if (current && current.type !== 'commit') throw new Error('Expected a lightweight channel tag');
  const save = (name, target) => {
    const existing = lookup(name);
    if (!existing) call('git/refs', 'POST', { ref: 'refs/tags/' + name, sha: target });
    else if (existing.sha !== target) throw new Error('Refusing to overwrite existing tag ' + name);
  };
  return {
    save: (target = sha) => save(tag, target),
    cleanup(releaseId, filename, target = sha) {
      const archived = call('releases/' + releaseId);
      if (archived.tag_name !== tag || archived.draft || lookup(tag)?.sha !== target ||
          !archived.assets.some(a => a.name === filename && a.state === 'uploaded'))
        throw new Error('Archive verification failed. Keeping channel tag.');
      const ref = lookup(entry);
      if (!ref) return;
      if (ref.sha !== current?.sha || ref.type !== 'commit' || call('releases/tags/' + entry))
        throw new Error('Channel changed or is still in use. Keeping channel tag.');
      call('git/refs/tags/' + entry, 'DELETE');
    },
    original: current?.sha
  };
}

// One-time migration of the legacy releases. Preserve the release IDs, assets and original commits.
export function prepare(entry, sha, call = api) {
  if (!isRolling(entry)) throw new Error('Invalid channel');
  const old = call('releases/tags/' + entry);
  if (!old) return;
  const jars = old.assets.filter(a => /^advancedrocketry-[0-9][a-zA-Z0-9.+_-]*\.jar$/.test(a.name));
  if (jars.length !== 1 || old.immutable) throw new Error('Expected one existing JAR and a mutable release');
  const version = jars[0].name.slice('advancedrocketry-'.length, -4);
  const original = call('git/ref/tags/' + entry).object.sha;
  const tag = releaseTag(permanentTag(version, old.prerelease ? 'beta' : 'release'), old.id, original, call);
  const history = archive(entry, tag, sha, call);
  if (history.original !== original) throw new Error('Channel changed during migration');
  history.save(original);
  call('releases/' + old.id, 'PATCH', { tag_name: tag });
  history.cleanup(old.id, jars[0].name, original);
}

if (import.meta.main) prepare(process.env.ENTRY, process.env.BUILD_SHA);
