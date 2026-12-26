package app.noam.patches.bump.misc.extension

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.noam.patches.bump.shared.Constants
import app.noam.patches.bump.shared.code
import app.noam.patches.bump.shared.methodReference
import com.android.tools.smali.dexlib2.Opcode

/** Gives the extension the app's context. */
internal val extensionHookPatch = bytecodePatch(
    description = "Connects the Morphe extension to the app.",
) {
    extendWith(Constants.EXTENSION_FILE)

    execute {
        // LocationApplication keeps onCreate() in its obfuscated parent class.
        var type: String? = Constants.APPLICATION
        while (type != null && type != "Landroid/app/Application;") {
            val classDef = classDefBy(type)
            val onCreate = classDef.methods.firstOrNull { it.name == "onCreate" && it.parameterTypes.isEmpty() && it.returnType == "V" }
            if (onCreate != null) {
                val superCall = onCreate.code().indexOfFirst {
                    it.opcode == Opcode.INVOKE_SUPER && it.methodReference?.name == "onCreate"
                }
                if (superCall < 0) throw PatchException("$type.onCreate() never calls super.onCreate()")
                mutableClassDefBy(type).methods.single { it.name == "onCreate" && it.parameterTypes.isEmpty() }
                    .addInstruction(superCall + 1, "invoke-static/range { p0 .. p0 }, ${Constants.UTILS}->onApplicationCreate(Landroid/app/Application;)V")
                return@execute
            }
            type = classDef.superclass
        }
        throw PatchException("No onCreate() in ${Constants.APPLICATION} or its parents")
    }
}
