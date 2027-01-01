import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { afterEach, describe, expect, it, vi } from 'vitest';

const roots: string[] = [];

const createRoot = (): string => {
  const root = mkdtempSync(path.join(tmpdir(), 'openbank-docs-'));
  roots.push(root);
  mkdirSync(path.join(root, 'docs'), { recursive: true });
  return root;
};

const writeDoc = (root: string, file: string, content: string): void => {
  const target = path.join(root, 'docs', file);
  mkdirSync(path.dirname(target), { recursive: true });
  writeFileSync(target, content);
};

const loadDocsModule = async (root: string, nodeEnv = 'test') => {
  vi.resetModules();
  vi.spyOn(process, 'cwd').mockReturnValue(root);
  vi.stubEnv('NODE_ENV', nodeEnv);
  return import('./docs');
};

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllEnvs();
  while (roots.length) {
    const root = roots.pop();
    if (root) rmSync(root, { recursive: true, force: true });
  }
});

describe('docs library', () => {
  it('loads markdown recursively, strips order prefixes, and builds page metadata', async () => {
    const root = createRoot();
    writeDoc(
      root,
      'README.md',
      `# Home &amp; Welcome

Intro text.

## Alpha!

## Alpha!

[First](./01-first.md#details)
[Outside](../SECURITY.md)

<script>alert('hidden')</script>
<style>.hidden{color:red}</style>
`
    );
    writeDoc(root, '01-first.md', `## Details\n\nFirst body.\n`);
    writeDoc(
      root,
      'nested/02-deep.md',
      `# Deep\n\n[Home](../README.md)\n[First](../01-first.md)\n`
    );

    const docs = await loadDocsModule(root);
    const pages = docs.getDocPages();

    expect(pages.map((page) => page.slug)).toEqual([
      '',
      'first',
      'nested/deep',
    ]);
    expect(pages[0].title).toBe('Home &amp; Welcome');
    expect(pages[1].title).toBe('01-first.md');

    const home = pages[0];
    expect(home.html).toContain('id="home-welcome"');
    expect(home.html).toContain('id="alpha"');
    expect(home.html).toContain('id="alpha-1"');
    expect(home.html).toContain('href="/docs/first/#details"');
    expect(home.html).toContain(
      'href="https://github.com/hieudoanm/@open.bank.java/workspace/blob/master/SECURITY.md"'
    );
    expect(home.toc).toEqual([
      { level: 2, id: 'alpha', text: 'Alpha!' },
      { level: 2, id: 'alpha-1', text: 'Alpha!' },
    ]);
    expect(home.text).toContain('Home & Welcome');
    expect(home.text).not.toContain('hidden');
    expect(home.text).not.toContain('color:red');

    const deep = pages[2];
    expect(deep.html).toContain('href="/docs/"');
    expect(deep.html).toContain('href="/docs/first/"');
  });

  it('caches pages until resetDocPagesForTests is called', async () => {
    const root = createRoot();
    writeDoc(root, 'README.md', '# Home\n');
    const docs = await loadDocsModule(root);

    expect(docs.getDocPages()).toHaveLength(1);
    writeDoc(root, '01-added.md', '# Added\n');
    expect(docs.getDocPages()).toHaveLength(1);

    docs.resetDocPagesForTests();
    expect(docs.getDocPages().map((page) => page.slug)).toEqual(['', 'added']);
  });

  it('prefixes generated documentation links with the production base path', async () => {
    const root = createRoot();
    writeDoc(root, 'README.md', '# Home\n\n[First](./01-first.md)\n');
    writeDoc(root, '01-first.md', '# First\n');

    const docs = await loadDocsModule(root, 'production');
    expect(docs.getDocPages()[0].html).toContain(
      'href="/@open.bank.java/workspace/docs/first/"'
    );
  });
});
