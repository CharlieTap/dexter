# Fragments

A file ends one of three ways:

| End | Result |
|---|---|
| `finish()` | the DEX file's bytes |
| `detach()` | everything defined in it as a `DexFragment` |
| `abort()` | nothing |

A `DexFragment` holds finished classes, their members and their code, but belongs to no file.
`add(fragment)` puts it into any open file, as if its classes and members had been defined there
at that point, in the order they were defined in the file it was detached from:

```kotlin
val worker = Dexter()
val draft = worker.beginFile()
val greeter = draft.addClass(ClassType("Lcom/example/Greeter;"), DexType.Object)
// ... write greeter's methods as usual
val fragment: DexFragment = draft.detach()

val file = Dexter().beginFile()
file.add(fragment)
val dex = file.finish()
```

Fragments are built with the same `beginFile()`, `addClass`, `ClassBuilder` and `CodeEmitter` as
any file, so code that writes into a `DexFile` can produce one without change. A fragment holds
whatever was defined before `detach()`: one class, or a class together with the classes that must
travel with it.

## Same bytes

A file built from fragments is byte for byte the file built by making the same definitions
directly, in the same order. It doesn't matter which `Dexter` built a fragment, whether that
`Dexter` was fresh or reused, or which thread it ran on. Adding fragments in a fixed order gives
the same bytes for any number of workers and any completion order.

A file that has had fragments added can itself be detached, and the result holds all of its
definitions in order, so fragments nest. A fragment detached from an empty file adds nothing.
Builders taken from a file before an `add` keep working after it.

## Threads

A `Dexter` and everything it returns are used from one thread at a time, and a `Dexter` has one
file open at a time. A fragment never changes and doesn't refer to the `Dexter` that built it,
so it can be passed to another thread, kept, and added to any number of files, from several
threads at once.

To build classes in parallel, give each worker thread its own `Dexter`, detach a fragment per
unit of work, and add the fragments to one file on one thread. Here `compile` begins a file,
defines the source's classes and returns `detach()`:

```kotlin
private val dexters = ThreadLocal.withInitial { Dexter() }

val futures = sources.map { source ->
    executor.submit(Callable { compile(dexters.get(), source) })
}

val file = Dexter().beginFile()
for (future in futures) file.add(future.get())
val dex = file.finish()
```

A thread that holds a file open and also builds fragments needs a second `Dexter` for them.

## Full files

`add` either adds the whole fragment or changes nothing. If the file can't hold it, it throws
`DexterFileFullException`; if the file already defines one of its classes, it throws
`IllegalArgumentException`. Either way the file still holds everything defined before, so you can
`finish()` it and add the same fragment to the next one.

A fragment is built under its `Dexter`'s limits, so it always fits an empty file whose `Dexter`
has the same options. That keeps a packing loop from ever finishing an empty file:

```kotlin
fun pack(dexter: Dexter, fragments: List<DexFragment>): List<ByteArray> {
    val files = ArrayList<ByteArray>()
    var file = dexter.beginFile()
    for (fragment in fragments) {
        try {
            file.add(fragment)
        } catch (full: DexterFileFullException) {
            files += file.finish()
            file = dexter.beginFile()
            file.add(fragment)
        }
    }
    files += file.finish()
    return files
}
```

The id limits (`maxTypes`, `maxPrototypes`, `maxFieldReferences`, `maxMethodReferences` and
`maxStrings`) are options, so a packer can leave headroom in each file, and tests can fill a file
without generating 65,536 ids; see [Limits and versions](limits.md).

A method keeps the size cap it was written under. `add` doesn't check `maxMethodCodeUnits` again.
