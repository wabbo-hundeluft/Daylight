// The i686 CABAC assembler contains absolute relocations unsuitable for Android shared libraries.
#include "config.h"
#undef HAVE_INLINE_ASM
#define HAVE_INLINE_ASM 0
