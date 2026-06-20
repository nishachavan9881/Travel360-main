import React from 'react';
import { render, screen, within, fireEvent } from '@testing-library/react';
import DataTable from './DataTable';

const columns = [
  { key: 'name', label: 'Name', accessor: 'name' },
  { key: 'age', label: 'Age', accessor: 'age' },
];
const data = [
  { id: 1, name: 'Bob', age: 30 },
  { id: 2, name: 'Alice', age: 25 },
];

function bodyRowTexts() {
  const table = screen.getByRole('table');
  const rows = within(table).getAllByRole('row');
  // rows[0] is the header row
  return rows.slice(1).map(r => r.textContent);
}

describe('DataTable', () => {
  test('renders a row per data item', () => {
    render(<DataTable columns={columns} data={data} />);
    expect(screen.getByText('Bob')).toBeInTheDocument();
    expect(screen.getByText('Alice')).toBeInTheDocument();
  });

  test('sorting by a column reorders rows (asc then desc)', () => {
    render(<DataTable columns={columns} data={data} />);

    // Initial order is data order: Bob, then Alice
    expect(bodyRowTexts()[0]).toContain('Bob');

    // Click "Name" header -> ascending => Alice first
    fireEvent.click(screen.getByText(/Name/));
    expect(bodyRowTexts()[0]).toContain('Alice');

    // Click again -> descending => Bob first
    fireEvent.click(screen.getByText(/Name/));
    expect(bodyRowTexts()[0]).toContain('Bob');
  });

  test('filters rows via the search box', () => {
    render(<DataTable columns={columns} data={data} />);
    fireEvent.change(screen.getByPlaceholderText('Search...'), { target: { value: 'ali' } });

    expect(screen.getByText('Alice')).toBeInTheDocument();
    expect(screen.queryByText('Bob')).not.toBeInTheDocument();
  });

  test('shows the empty message when there is no data', () => {
    render(<DataTable columns={columns} data={[]} emptyMessage="Nothing here" />);
    expect(screen.getByText('Nothing here')).toBeInTheDocument();
  });
});
