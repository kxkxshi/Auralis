"use strict";

const { createInbox } = require("./inbox");
const { PHONE_ID } = require("./usage");

const MAX_PER_PHONE_AND_DAY = 3;
const MAX_NAME_LENGTH = 30;
const MAX_TEXT_LENGTH = 200;

/** Returns null when the wish is empty, too long, or not sent by the app. */
function parseWish(text) {
  try {
    const wish = JSON.parse(text);
    const [name, message] = [wish.name.trim(), wish.text.trim()];
    const isValid =
      PHONE_ID.test(wish.id) && message &&
      [...name].length <= MAX_NAME_LENGTH && [...message].length <= MAX_TEXT_LENGTH;
    return isValid ? { phone: wish.id, name, text: message } : null;
  } catch {
    return null;
  }
}

/** Messages that people send to the owner from an announcement. */
const createWishes = (options) => createInbox({ ...options, name: "wishes", maxPerPhone: MAX_PER_PHONE_AND_DAY });

module.exports = { createWishes, parseWish };
