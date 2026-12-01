package io.github.charlietap.dexter

import io.github.charlietap.dexter.internal.DetachedClasses
import io.github.charlietap.dexter.internal.DetachedPools
import io.github.charlietap.dexter.internal.code.DetachedCode

/**
 * Classes that are finished but belong to no file: what [DexFile.detach] returns and [DexFile.add] takes.
 *
 * A fragment never changes and does not refer to the Dexter that built it. It can be passed to another
 * thread, kept, and added to any number of files. Built under the same options as the file it is added
 * to, it always fits that file when the file is empty.
 */
public class DexFragment internal constructor(
    internal val pools: DetachedPools,
    internal val classes: DetachedClasses,
    internal val code: DetachedCode,
)
