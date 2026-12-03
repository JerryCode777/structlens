package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingSheet

/**
 * The sheet a demo case attaches when its owner declares structural drawings and the story is that
 * they were handed over. Like the demo photographs it has no file: it is a record, shown as one.
 * Without it the screening would report, rightly, that the declared drawings were not seen.
 */
internal fun demoStructuralDrawings(): List<DrawingSheet> =
    listOf(DrawingSheet(id = "sheet-structural", uri = "demo://drawing-structural", kind = DrawingKind.STRUCTURAL))
