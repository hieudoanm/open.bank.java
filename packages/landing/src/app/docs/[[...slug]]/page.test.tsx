import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const docsMock = vi.hoisted(() => ({
  getDocPages: vi.fn(),
}));

const navigationMock = vi.hoisted(() => ({
  notFound: vi.fn(() => {
    throw new Error('NEXT_NOT_FOUND');
  }),
}));

vi.mock('@/lib/docs', () => ({ getDocPages: docsMock.getDocPages }));
vi.mock('next/navigation', () => ({ notFound: navigationMock.notFound }));

import DocsPage, { generateMetadata, generateStaticParams } from './page';

const pages = [
  {
    slug: '',
    title: 'Documentation home',
    html: '<p>Home body</p>',
    toc: [],
    text: 'Home body',
  },
  {
    slug: 'guide/install',
    title: 'Install guide',
    html: '<p>Install body</p>',
    toc: [{ id: 'install', text: 'Install', level: 2 }],
    text: `${'Install body '.repeat(30)}end`,
  },
];

describe('DocsPage', () => {
  beforeEach(() => {
    docsMock.getDocPages.mockReturnValue(pages);
  });

  it('generates static params for the index and nested documents', () => {
    expect(generateStaticParams()).toEqual([
      { slug: [] },
      { slug: ['guide', 'install'] },
    ]);
  });

  it('generates metadata for the documentation index', async () => {
    const metadata = await generateMetadata({
      params: Promise.resolve({}),
    });
    expect(metadata.title).toBe('Documentation home');
    expect(metadata.description).toBe('Home body');
    expect(metadata.alternates).toEqual({ canonical: '/docs/' });
  });

  it('generates bounded metadata for nested documents', async () => {
    const metadata = await generateMetadata({
      params: Promise.resolve({ slug: ['guide', 'install'] }),
    });
    expect(metadata.title).toBe('Install guide');
    expect(String(metadata.description)).toHaveLength(160);
    expect(metadata.alternates).toEqual({ canonical: '/docs/guide/install/' });
  });

  it('renders the requested document', async () => {
    render(
      await DocsPage({
        params: Promise.resolve({ slug: ['guide', 'install'] }),
      })
    );
    expect(screen.getByText('Install body')).toBeInTheDocument();
  });

  it('calls notFound for an unknown document', async () => {
    await expect(
      DocsPage({ params: Promise.resolve({ slug: ['missing'] }) })
    ).rejects.toThrow('NEXT_NOT_FOUND');
    expect(navigationMock.notFound).toHaveBeenCalled();
  });
});
