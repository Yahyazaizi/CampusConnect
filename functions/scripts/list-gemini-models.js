// Liste les modèles Gemini réellement utilisables avec TA clé (generateContent), pour choisir GEMINI_MODEL.
// Usage (la clé reste dans ton terminal, jamais dans un fichier versionné) :
//   cd functions && GEMINI_API_KEY=xxxx node scripts/list-gemini-models.js
const { GoogleGenAI } = require("@google/genai");
if (!process.env.GEMINI_API_KEY) { console.error("Définis GEMINI_API_KEY dans l'environnement."); process.exit(1); }
(async () => {
  const ai = new GoogleGenAI({ apiKey: process.env.GEMINI_API_KEY });
  const pager = await ai.models.list();
  for await (const m of pager) {
    if ((m.supportedActions ?? []).includes("generateContent")) console.log(m.name?.replace(/^models\//, ""));
  }
})().catch((e) => { console.error("Échec :", e.message); process.exit(1); });
