import React from 'react';
import { render, screen, fireEvent } from '@testing-library/react';
import ExportCsvButton from './ExportCsvButton';

describe('ExportCsvButton', () => {
  let createSpy, revokeSpy, clickSpy;

  beforeEach(() => {
    createSpy = jest.fn(() => 'blob:mock');
    revokeSpy = jest.fn();
    // jsdom does not implement these by default
    URL.createObjectURL = createSpy;
    URL.revokeObjectURL = revokeSpy;
    clickSpy = jest.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
  });

  afterEach(() => {
    clickSpy.mockRestore();
  });

  const columns = [{ key: 'name', label: 'Name' }, { key: 'age', label: 'Age' }];
  const data = [{ name: 'Bob', age: 30 }];

  test('builds a CSV blob and triggers a download on click', async () => {
    render(<ExportCsvButton data={data} columns={columns} filename="people.csv" />);

    fireEvent.click(screen.getByText(/Export CSV/));

    expect(createSpy).toHaveBeenCalledTimes(1);
    expect(clickSpy).toHaveBeenCalledTimes(1);

    // createObjectURL received the real Blob; read it with FileReader (jsdom supports it).
    const blob = createSpy.mock.calls[0][0];
    const csv = await new Promise((resolve) => {
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result);
      reader.readAsText(blob);
    });
    expect(csv).toContain('Name,Age');
    expect(csv).toContain('"Bob"');
    expect(csv).toContain('"30"');
  });

  test('does nothing when there is no data', () => {
    render(<ExportCsvButton data={[]} columns={columns} />);
    fireEvent.click(screen.getByText(/Export CSV/));
    expect(createSpy).not.toHaveBeenCalled();
  });
});
