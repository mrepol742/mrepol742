import fs from "node:fs";

const URL_PHOTO = "https://www.melvinjonesrepol.com/images/935781731_1163378129396971_945392227594337201_n.jpg";
const SVG = new URL("me-header.svg", import.meta.url);

async function main() {
  const response = await fetch(URL_PHOTO, {
    headers: { "User-Agent": "Mozilla/5.0" },
    signal: AbortSignal.timeout(30000),
  });
  if (!response.ok) throw new Error(`Download failed with status ${response.status}.`);

  const data = Buffer.from(await response.arrayBuffer());
  if (data[0] !== 0xff || data[1] !== 0xd8) throw new Error("The download is not a JPEG.");

  const text = fs.readFileSync(SVG, "utf8");
  const slot = /(<image href=")[^"]*(")/;
  if (!slot.test(text)) throw new Error("Photo slot not found.");

  const uri = `data:image/jpeg;base64,${data.toString("base64")}`;
  fs.writeFileSync(SVG, text.replace(slot, (_, start, end) => start + uri + end));
  console.log("Done. Upload me-header to GitHub.");
}

main().catch((error) => {
  console.error(`${error.message} Nothing was changed.`);
  process.exit(1);
});
