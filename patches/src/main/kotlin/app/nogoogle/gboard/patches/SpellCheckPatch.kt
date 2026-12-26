package app.nogoogle.gboard.patches

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

/** Every language with both a Gboard keyboard and a Google dictionary that Gboard's spell checker doesn't list. */
private val SPELL_CHECK_LANGUAGES = (
    "aa ab abr abs ace acf ach ada adx ady ahr aii ajg ak aln als alz ami an anp anw ast av awa ay ba bah bal ban " +
    "bar bas bbc bbj bcc bci bcl bcq bem ber bew bft bfy bfz bgc bgn bgp bgq bgx bgz bhb bho bi bin bjj bjn blt " +
    "bm bmm bns bo bom bpr bpy bqi br brh brx bss btm bto bts btx btz bud bug bum bxg bxk bxm bxr bzc cbk cce cdo " +
    "ce cgg ch cho chr chw cja cjk cjm cld cnh co cop cps crh crs csb ctg cu cv cyo dag dar dcc dga dhd din diq " +
    "dje dng dnj doi drs dsb dtp dty dv dyu dzg ee efi egl eo ewo ext fan fat fay ff fj fo fon fub fuc fuh fur " +
    "fuv fy gag gax gay gbm gbo gcf gcr gd gdq gdx gez gil gjk gju glk gmv gn gno gog gor gpe gqr grt gsw guc gur " +
    "gux guz gv gvl gwc gyn hac hae hak haq haw hay haz hdy hea heh hif hil hlb hmn hnd hne hni hno ho hoj hrx " +
    "hsb ht hvn hwc ia iba ibb igb igl ii ijc ilo inh iso itv ium jam jax jbo kaa kac kam kao kbd kbp kbr kde kek " +
    "kfq kfr kfy kg kge kha khg khw ki kiu kj kjg kjp kl kmb kmz kne kng knn ko koi kok koo kr krc kri krj krl " +
    "kru ks ksh ksw ktb ktu ku kum kv kvx kw kxm kxu la lad laj las lb lbe led lep lew lez lg lgg lhu li lif lij " +
    "liv ljp lki lkt lld lmn lmo ln lon lrc lrl ltg lu lua luo lus luz mad mag mai mak mas max mcn mde mdf mdh " +
    "mdr mel men meo mer mfa mfb mfp mfq mg mgh mhr mhy mi min mjl mki mkw mmr mnb mni mnk mnp mog mos mpg mqj " +
    "mqy mrj mrw msi mt mtq mtr mui mup mve mvp mvy mwm mww myv myx mzn na nah nan nap ndc nde nds new ng nga ngl " +
    "nia nij niq niu nnb nod noe nr nso nup nut nv ny nyf nym nyn nyo nyy oc oj olo om os pag pam pap pcc pcd pfl " +
    "phr pko plk plt pmf pms pmy pnt pov prk pse psh psi pua qu quc qug quy quz qxq rcf rhg rim rki rkt rm rmn " +
    "rmy rn rue rw rwr sa sah sas sat saz sba sc sck scl scn sco sda sdc sdh se sef seh sg sgc sgj sgs sgw shn " +
    "sid sjp skg skr sm sn snk sop sou spp srn srr ss st stv sty su suk swv sxu syc syl szl tab taj tcy tdd tdx " +
    "tem teo tet tg ti tiv tkl tks tl tll tly tn to tpi trf trp trw ts tsc tsg tt ttj tts tum tuv tvl ty tyv tyz " +
    "udm ug umb unr uum vah vas ve vec vel vep vkt vls vmf vmw vro wa wal war wbr wes wne wo wry xal xmf xmm xnr " +
    "xog xon xsr yaf yao ydd yi ymm yua za zea zne zyb zyj"
).split(' ')

/** ISO 639 codes that Android changed in version 15: new to old. */
private val RENAMED_LANGUAGES = mapOf("he" to "iw", "id" to "in", "yi" to "ji")

@Suppress("unused")
val spellCheckLanguagesPatch = resourcePatch(
    name = "Spell check in all languages",
    description = "Spell check in every language Gboard has a keyboard and a dictionary for, instead of about 90 of them. " +
        "Also fixes the languages whose code changed in Android 15 (Hebrew and Indonesian). Needs Gboard as the spell checker.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_GBOARD)

    execute {
        // Android only opens a spell checker for the languages in its list, and compares the codes as text: apps for
        // Android 15 and later say "he" where Gboard's list says "iw". Before that it's the other way around, so there
        // are two lists. Which dictionary checks the text is up to the keyboard in use, as before.
        val list = "res/xml/spell_checker.xml"
        val newList = "res/xml-v35/spell_checker.xml"
        get(newList).apply { parentFile.mkdirs() }.writeText(get(list).readText())

        fun edit(path: String, code: (String) -> String) = document(path).use { doc ->
            val nodes = doc.getElementsByTagName("subtype")
            val present = (0 until nodes.length).map { nodes.item(it) as Element }
            if (present.size < 50) throw PatchException("spell checker: languages not found")
            val seen = HashSet<String>()
            for (subtype in present) {
                val locale = subtype.getAttributeNS(ANDROID_NS, "subtypeLocale").ifEmpty { subtype.getAttribute("android:subtypeLocale") }
                if (locale.isEmpty()) throw PatchException("spell checker: language without a code")
                val current = code(locale)
                if (current != locale) subtype.setAttributeNS(ANDROID_NS, "android:subtypeLocale", current)
                seen += current
            }
            for (language in SPELL_CHECK_LANGUAGES.map(code)) {
                if (!seen.add(language)) continue
                val subtype = present.first().cloneNode(true) as Element
                subtype.setAttributeNS(ANDROID_NS, "android:subtypeLocale", language)
                // Without it Android reads "tl" as "fil".
                subtype.setAttributeNS(ANDROID_NS, "android:languageTag", language)
                doc.documentElement.appendChild(subtype)
            }
        }
        val old = RENAMED_LANGUAGES
        val new = old.entries.associate { (new, old) -> old to new }
        edit(list) { old[it] ?: it }
        edit(newList) { new[it] ?: it }
    }
}
