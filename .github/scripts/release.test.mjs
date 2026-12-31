import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { modInfo, publish, releaseBody, syncDescription } from './release.mjs';

const properties = readFileSync('gradle.properties', 'utf8');
const jar = Buffer.from('test artifact');
const env = {
  GITHUB_REPOSITORY: 'example/mod', GH_TOKEN: 'test-only',
  MODRINTH_PROJECT_ID: 'myMod', MODRINTH_TOKEN: 'test-only',
  CURSEFORGE_PROJECT_ID: '123', CURSEFORGE_TOKEN: 'test-only'
};

test('preserve hand-written text without repeating the generated section', () => {
  const info = modInfo(properties, false);
  const text = '手写说明 / Notes\n\n- Keep this';
  const first = releaseBody(info, text, 'PR #1');
  assert.equal(releaseBody(info, first, 'PR #1'), first);
  assert.equal(releaseBody(info, first, 'PR #2'), releaseBody(info, text, 'PR #2'));
  assert.throws(() => modInfo('mod_version=../bad', false));
});

for (const prerelease of [false, true]) {
  test('publish the same Jar with an arbitrary tag, prerelease=' + prerelease, async t => {
    const release = { id: 42, tag_name: "测试/tag-'$(example)", prerelease, body: '手写 / Manual', assets: [] };
    const event = { action: 'published', release: structuredClone(release) };
    const info = modInfo(properties, prerelease);
    const uploaded = [];
    const run = (target, config = env) => publish(target, config, event, properties, name => {
      assert.equal(name, info.filename);
      return jar;
    });
    t.mock.method(globalThis, 'fetch', async (url, options) => {
      const { hostname, pathname, searchParams } = new URL(url);
      if (hostname === 'api.github.com') {
        if (pathname.endsWith('/generate-notes')) {
          assert.equal(JSON.parse(options.body).tag_name, release.tag_name);
          return Response.json({ body: 'PR #7' });
        }
        assert.equal(pathname, '/repos/example/mod/releases/42');
        if (options.method === 'PATCH') Object.assign(release, JSON.parse(options.body));
        return Response.json(release);
      }
      uploaded.push(hostname);
      if (hostname === 'uploads.github.com') {
        assert.equal(searchParams.get('name'), info.filename);
        assert.deepEqual(options.body, jar);
        release.assets.push({ name: info.filename, state: 'uploaded',
          digest: 'sha256:' + createHash('sha256').update(jar).digest('hex') });
      } else {
        const file = options.body.get('file');
        assert.equal(file.name, info.filename);
        assert.deepEqual(Buffer.from(await file.arrayBuffer()), jar);
        const mr = hostname === 'api.modrinth.com';
        const data = JSON.parse(options.body.get(mr ? 'data' : 'metadata'));
        assert.equal(mr ? data.version_type : data.releaseType, prerelease ? 'beta' : 'release');
        assert.match(data.changelog, /手写 \/ Manual/);
        assert.match(data.changelog, /PR #7/);
        if (mr) {
          assert.equal(data.version_number, info.version);
          assert.deepEqual(data.loaders, ['neoforge']);
          assert.deepEqual(data.game_versions, [info.mc]);
        } else {
          assert.equal(pathname, '/api/projects/123/upload-file');
          assert.deepEqual(data.gameVersionNames, [info.mc, 'NeoForge']);
        }
      }
      return Response.json({ id: 1 });
    });
    await run('github');
    await run('github');
    assert.equal(release.name, info.title);
    assert.ok(!release.name.includes(release.tag_name));
    assert.equal(release.body.match(/PR #7/g).length, 1);
    await assert.rejects(run('modrinth', { ...env, MODRINTH_TOKEN: '' }), /MODRINTH_TOKEN/);
    await run('modrinth');
    await run('curseforge');
    assert.deepEqual(uploaded, ['uploads.github.com', 'api.modrinth.com', 'minecraft.curseforge.com']);
    release.assets[0].digest = 'sha256:wrong';
    await assert.rejects(run('github'), /Refusing to overwrite/);
    release.draft = true;
    await assert.rejects(run('github'), /Release changed/);
  });
}

test('sync only the shared project description and accept empty responses', async t => {
  const text = readFileSync('MOD_DESCRIPTION.md', 'utf8');
  const mock = t.mock.method(globalThis, 'fetch', async (url, options) => {
    if (options.method === 'PATCH') {
      assert.equal(url, 'https://api.modrinth.com/v2/project/myMod');
      assert.deepEqual(JSON.parse(options.body), { body: text });
    } else {
      assert.equal(url, 'https://minecraft.curseforge.com/api/projects/123/update-project');
      assert.equal(options.method, 'POST');
      assert.deepEqual(JSON.parse(options.body.get('metadata')), { description: text, descriptionType: 'markdown' });
    }
    return new Response(null, { status: 204 });
  });
  for (const platform of ['modrinth', 'curseforge']) {
    await assert.rejects(syncDescription(platform, env, '  '), /empty/);
    await syncDescription(platform, env, text);
  }
  assert.equal(mock.mock.callCount(), 2);
  mock.mock.mockImplementation(async () => new Response(null, { status: 403 }));
  await assert.rejects(syncDescription('modrinth', env, text), /HTTP 403/);
});
