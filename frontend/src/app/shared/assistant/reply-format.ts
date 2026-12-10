/** A run of text inside a line; `bold` runs come from **Markdown** emphasis. */
export interface TextRun {
  text: string;
  bold: boolean;
}

/** One block of an assistant reply, ready to render as plain Angular template output (never HTML). */
export type ReplyBlock =
  | { kind: 'paragraph'; runs: TextRun[] }
  | { kind: 'list'; items: TextRun[][] };

const TABLE_SEPARATOR = /^:?-{2,}:?$/;
const BULLET = /^\s*(?:[-*•]|\d+[.)])\s+(.*)$/;
const HEADING = /^\s*#{1,6}\s+(.*)$/;

/** True for a Markdown table separator such as |---|:---:|. */
function isSeparatorRow(line: string): boolean {
  const cells = line
    .trim()
    .replace(/^\|/, '')
    .replace(/\|$/, '')
    .split('|')
    .map((cell) => cell.trim().replace(/\s/g, ''));
  return cells.length > 0 && cells.every((cell) => TABLE_SEPARATOR.test(cell));
}

/** Splits a line into bold and plain runs, and removes stray Markdown markers. */
export function inlineRuns(line: string): TextRun[] {
  const runs: TextRun[] = [];
  const parts = line.split(/\*\*(.+?)\*\*/);
  parts.forEach((part, index) => {
    const text = part.replace(/[`*]/g, '');
    if (text.length > 0) {
      runs.push({ text, bold: index % 2 === 1 });
    }
  });
  return runs;
}

/** Turns a Markdown table row into one list item: the first cell in bold, the rest after a dash. */
function tableRowItem(line: string): TextRun[] | null {
  if (isSeparatorRow(line)) {
    return null;
  }
  const cells = line
    .trim()
    .replace(/^\|/, '')
    .replace(/\|$/, '')
    .split('|')
    .map((cell) => cell.trim());
  const [first, ...rest] = cells;
  const runs: TextRun[] = inlineRuns(first).map((run) => ({ ...run, bold: true }));
  const tail = rest.filter((cell) => cell.length > 0).join(' · ');
  if (tail.length > 0) {
    runs.push({ text: ' — ', bold: false }, ...inlineRuns(tail));
  }
  return runs.length > 0 ? runs : null;
}

/**
 * Converts a model reply with light Markdown (bold, bullets, headings, tables) into plain blocks.
 * Only text is produced; the template renders it with interpolation, so nothing is injected as HTML.
 */
export function formatReply(reply: string): ReplyBlock[] {
  const blocks: ReplyBlock[] = [];
  let list: TextRun[][] | null = null;

  const flushList = (): void => {
    if (list && list.length > 0) {
      blocks.push({ kind: 'list', items: list });
    }
    list = null;
  };

  const lines = reply.split(/\r?\n/).map((line) => line.trimEnd());

  lines.forEach((line, index) => {
    if (line.trim().length === 0) {
      flushList();
      return;
    }

    if (line.trim().startsWith('|')) {
      // A row directly above a separator row is the table header; its labels are not repeated.
      const next = lines[index + 1]?.trim() ?? '';
      if (next.startsWith('|') && isSeparatorRow(next)) {
        return;
      }
      const item = tableRowItem(line);
      if (item) {
        list = list ?? [];
        list.push(item);
      }
      return;
    }

    const bullet = BULLET.exec(line);
    if (bullet) {
      list = list ?? [];
      list.push(inlineRuns(bullet[1]));
      return;
    }

    flushList();
    const heading = HEADING.exec(line);
    const content = heading ? heading[1] : line;
    const runs = inlineRuns(content);
    if (heading) {
      runs.forEach((run) => (run.bold = true));
    }
    if (runs.length > 0) {
      blocks.push({ kind: 'paragraph', runs });
    }
  });
  flushList();
  return blocks;
}
