// node --test .github/scripts/curseforge-local.test.mjs
// Set TEST_JAR to exercise the same multipart encoder with an actual local build.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { once } from 'node:events';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { modInfo, releaseBody, retryCurseForge } from './release.mjs';

test('CurseForge multipart upload and retry over loopback only', async t => {
  const properties = readFileSync('gradle.properties', 'utf8');
  const bytes = process.env.TEST_JAR ? readFileSync(process.env.TEST_JAR) : Buffer.from('fixture');
  const info = modInfo(properties, '0.0.1', 'beta');
  const live = {
    id: 1, prerelease: true, body: releaseBody(info, '', 'Local test'),
    assets: [{name:info.filename, state:'uploaded', browser_download_url:'https://fixture.invalid/jar',
      digest:'sha256:' + createHash('sha256').update(bytes).digest('hex')}]
  };
  const env = {GITHUB_REPOSITORY:'example/mod', RELEASE_ID:'1', GH_TOKEN:'fixture',
    CURSEFORGE_PROJECT_ID:'1923140', CURSEFORGE_TOKEN:'fixture'};
  // The environment IDs are deliberately synthetic. The uploader must resolve them by name.
  const versions = [{name:'1.21.1',id:11779},{name:'NeoForge',id:10150},
    {name:'Server',id:44},{name:'Client',id:33}];
  const received = [];
  const server = createServer(async (req,res) => {
    try {
      const form = await new Response(req, {headers:{'content-type':req.headers['content-type']}}).formData();
      const data = JSON.parse(form.get('metadata'));
      received.push({path:req.url, data, file:form.get('file')});
      res.setHeader('Content-Type','application/json');
      if (!data.gameVersions?.some(id => [33,44].includes(id))) {
        res.statusCode = 400;
        res.end(JSON.stringify({errorCode:1021,errorMessage:'Missing environment'}));
      } else res.end(JSON.stringify({id:445}));
    } catch (error) {
      res.writeHead(400).end(String(error));
    }
  });
  server.listen(0,'127.0.0.1');
  await once(server,'listening');
  t.after(() => server.close());
  const local = 'http://127.0.0.1:' + server.address().port;
  const http = globalThis.fetch;
  t.mock.method(globalThis,'fetch', async (url,opts={}) => {
    const u = new URL(url);
    if (u.hostname === 'api.github.com') {
      if (opts.method === 'PATCH') Object.assign(live, JSON.parse(opts.body));
      return Response.json(u.search ? [live] : live);
    }
    if (u.hostname === 'fixture.invalid') return new Response(bytes);
    assert.equal(u.hostname,'minecraft.curseforge.com');
    if (u.pathname === '/api/game/versions') return Response.json(versions);
    return http(local + u.pathname, {...opts, redirect:'error'});
  });
  await retryCurseForge(env,properties);
  await retryCurseForge(env,properties);
  assert.deepEqual(received.map(r => r.path),['/api/projects/1923140/upload-file','/api/projects/1923140/update-file']);
  for (const {data} of received) {
    assert.deepEqual(data.gameVersions,[11779,10150,33,44]);
    assert.ok(data.relations.projects.every(p => Number.isInteger(p.projectID)));
  }
  assert.deepEqual(Buffer.from(await received[0].file.arrayBuffer()),bytes);
  assert.equal(received[1].file,null);
  assert.equal(received[1].data.fileID,445);
});
