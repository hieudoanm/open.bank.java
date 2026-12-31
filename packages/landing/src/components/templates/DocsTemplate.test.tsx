import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import DocsTemplate from './DocsTemplate';

const pages = [
  { slug: '', title: 'Overview' },
  { slug: 'guide/install', title: 'Install' },
  { slug: 'guide/api', title: 'API' },
];

const middleDoc = {
  slug: 'guide/install',
  title: 'Install',
  html: '<h2>Install heading</h2><p>Install body</p>',
  toc: [
    { id: 'install-heading', text: 'Install heading', level: 2 },
    { id: 'nested-heading', text: 'Nested heading', level: 3 },
  ],
};

describe('DocsTemplate', () => {
  it('renders navigation, content, table of contents, and previous/next links', () => {
    render(<DocsTemplate doc={middleDoc} pages={pages} />);

    expect(screen.getAllByLabelText('Documentation').length).toBeGreaterThan(0);
    expect(
      screen.getAllByRole('link', { name: 'Overview' })[0]
    ).toHaveAttribute('href', '/docs');
    expect(screen.getByText('Install body')).toBeInTheDocument();
    expect(screen.getByLabelText('On this page')).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: 'Nested heading' }).parentElement
    ).toHaveClass('pl-4');
    expect(
      screen.getAllByRole('link', { name: /Overview/ }).length
    ).toBeGreaterThan(0);
    expect(screen.getByText('Previous')).toBeInTheDocument();
    expect(screen.getByText('Next')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /NextAPI/ })).toHaveAttribute(
      'href',
      '/docs/guide/api'
    );
  });

  it('omits the table of contents and previous link for the first page', () => {
    render(
      <DocsTemplate
        doc={{ ...middleDoc, slug: '', title: 'Overview', toc: [] }}
        pages={pages}
      />
    );

    expect(screen.queryByLabelText('On this page')).not.toBeInTheDocument();
    expect(screen.queryByText('Previous')).not.toBeInTheDocument();
    expect(screen.getByText('Next')).toBeInTheDocument();
  });
});
