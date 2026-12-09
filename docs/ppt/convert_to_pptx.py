#!/usr/bin/env python3
"""
Convert Loan360-AI-Presentation.md to PowerPoint presentation
"""

from pptx import Presentation
from pptx.util import Inches, Pt
from pptx.enum.text import PP_ALIGN
from pptx.dml.color import RGBColor
import re

def parse_markdown_slides(md_file):
    """Parse markdown file into slides."""
    with open(md_file, 'r', encoding='utf-8') as f:
        content = f.read()

    # Split by --- (slide separator)
    slides_raw = content.split('\n---\n')

    slides = []
    for slide_raw in slides_raw:
        slide_raw = slide_raw.strip()
        if not slide_raw:
            continue

        lines = slide_raw.split('\n')
        slide_data = {
            'title': '',
            'content': []
        }

        # Extract title (first ## heading)
        for i, line in enumerate(lines):
            if line.startswith('## '):
                slide_data['title'] = line.replace('## ', '').strip()
                slide_data['content'] = '\n'.join(lines[i+1:]).strip()
                break

        if not slide_data['title'] and lines:
            # No ## heading, use first line as title
            slide_data['title'] = lines[0].replace('#', '').strip()
            slide_data['content'] = '\n'.join(lines[1:]).strip()

        slides.append(slide_data)

    return slides

def add_title_slide(prs, title, subtitle=''):
    """Add a title slide."""
    slide_layout = prs.slide_layouts[0]  # Title Slide layout
    slide = prs.slides.add_slide(slide_layout)

    title_shape = slide.shapes.title
    subtitle_shape = slide.placeholders[1]

    title_shape.text = title
    if subtitle:
        subtitle_shape.text = subtitle

    # Format title
    title_frame = title_shape.text_frame
    title_frame.paragraphs[0].font.size = Pt(44)
    title_frame.paragraphs[0].font.bold = True
    title_frame.paragraphs[0].font.color.rgb = RGBColor(0, 51, 102)

    return slide

def add_content_slide(prs, title, content):
    """Add a content slide."""
    slide_layout = prs.slide_layouts[1]  # Title and Content layout
    slide = prs.slides.add_slide(slide_layout)

    title_shape = slide.shapes.title
    title_shape.text = title

    # Format title
    title_frame = title_shape.text_frame
    title_frame.paragraphs[0].font.size = Pt(32)
    title_frame.paragraphs[0].font.bold = True
    title_frame.paragraphs[0].font.color.rgb = RGBColor(0, 51, 102)

    # Add content
    content_shape = slide.placeholders[1]
    text_frame = content_shape.text_frame
    text_frame.clear()

    # Parse content
    lines = content.split('\n')
    in_code_block = False
    code_lines = []

    for line in lines:
        line = line.rstrip()

        # Handle code blocks
        if line.startswith('```'):
            if in_code_block:
                # End of code block
                code_text = '\n'.join(code_lines)
                p = text_frame.add_paragraph()
                p.text = code_text
                p.font.name = 'Courier New'
                p.font.size = Pt(10)
                p.font.color.rgb = RGBColor(0, 0, 139)
                code_lines = []
            in_code_block = not in_code_block
            continue

        if in_code_block:
            code_lines.append(line)
            continue

        # Skip empty lines
        if not line:
            continue

        # Handle headers
        if line.startswith('### '):
            p = text_frame.add_paragraph()
            p.text = line.replace('### ', '')
            p.font.size = Pt(20)
            p.font.bold = True
            p.font.color.rgb = RGBColor(0, 51, 102)
            p.space_before = Pt(12)
        elif line.startswith('**') and line.endswith('**'):
            # Bold text
            p = text_frame.add_paragraph()
            p.text = line.replace('**', '')
            p.font.size = Pt(16)
            p.font.bold = True
            p.level = 0
        elif line.startswith('- ') or line.startswith('• '):
            # Bullet point
            p = text_frame.add_paragraph()
            p.text = line.replace('- ', '').replace('• ', '')
            p.font.size = Pt(14)
            p.level = 0
        elif line.startswith('  - ') or line.startswith('  • '):
            # Sub-bullet
            p = text_frame.add_paragraph()
            p.text = line.replace('  - ', '').replace('  • ', '')
            p.font.size = Pt(12)
            p.level = 1
        elif line.startswith('|'):
            # Table row (simplified)
            p = text_frame.add_paragraph()
            p.text = line.replace('|', ' | ')
            p.font.size = Pt(11)
            p.font.name = 'Courier New'
        else:
            # Regular text
            p = text_frame.add_paragraph()
            p.text = line
            p.font.size = Pt(14)
            p.level = 0

    return slide

def create_presentation(md_file, output_file):
    """Create PowerPoint presentation from markdown."""
    print(f"Reading {md_file}...")
    slides_data = parse_markdown_slides(md_file)

    print(f"Creating presentation with {len(slides_data)} slides...")
    prs = Presentation()
    prs.slide_width = Inches(10)
    prs.slide_height = Inches(7.5)

    for i, slide_data in enumerate(slides_data):
        print(f"  Adding slide {i+1}: {slide_data['title'][:50]}...")

        if i == 0:
            # First slide is title slide
            add_title_slide(prs, slide_data['title'], slide_data['content'][:100])
        else:
            add_content_slide(prs, slide_data['title'], slide_data['content'])

    print(f"Saving to {output_file}...")
    prs.save(output_file)
    print(f"✓ Presentation created successfully!")
    print(f"  Total slides: {len(slides_data)}")
    print(f"  Output: {output_file}")

if __name__ == '__main__':
    md_file = 'Loan360-AI-Presentation.md'
    output_file = 'Loan360-AI.pptx'

    try:
        create_presentation(md_file, output_file)
    except Exception as e:
        print(f"Error: {e}")
        import traceback
        traceback.print_exc()
