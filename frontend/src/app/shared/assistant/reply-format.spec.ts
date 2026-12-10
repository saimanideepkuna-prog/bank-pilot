import { formatReply, inlineRuns } from './reply-format';

describe('formatReply', () => {
  it('turns bold markers into bold runs without the asterisks', () => {
    expect(inlineRuns('Rate is **10% – 12%** per annum')).toEqual([
      { text: 'Rate is ', bold: false },
      { text: '10% – 12%', bold: true },
      { text: ' per annum', bold: false },
    ]);
  });

  it('renders a markdown table as readable list items and drops the separator row', () => {
    const reply = [
      '| Typical Personal-Loan Rate (approx.) | Notes |',
      '|---|---|',
      '| **10% – 12% per annum** | For borrowers with a strong credit score. |',
      '| **12% – 15% per annum** | Common for most retail banks. |',
    ].join('\n');

    const blocks = formatReply(reply);

    expect(blocks.length).toBe(1);
    expect(blocks[0].kind).toBe('list');
    if (blocks[0].kind !== 'list') {
      return;
    }
    expect(blocks[0].items.length).toBe(2);
    const first = blocks[0].items[0].map((run) => run.text).join('');
    expect(first).toBe('10% – 12% per annum — For borrowers with a strong credit score.');
    expect(first).not.toContain('|');
    expect(first).not.toContain('*');
  });

  it('keeps paragraphs and bullets separate', () => {
    const blocks = formatReply('Here is a summary.\n\n- Upload your payslip\n- Upload your ID proof');

    expect(blocks.map((block) => block.kind)).toEqual(['paragraph', 'list']);
    if (blocks[1].kind === 'list') {
      expect(blocks[1].items.length).toBe(2);
    }
  });

  it('treats headings as bold paragraphs', () => {
    const blocks = formatReply('## Eligibility');
    expect(blocks).toEqual([{ kind: 'paragraph', runs: [{ text: 'Eligibility', bold: true }] }]);
  });

  it('returns no blocks for an empty reply', () => {
    expect(formatReply('   ')).toEqual([]);
  });
});
