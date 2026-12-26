"use strict";

const { createInbox } = require("./inbox");
const { PHONE_ID, VERSION } = require("./usage");

const KINDS = ["idea", "problem"];
const MAX_PER_PHONE_AND_DAY = 5;
const MAX_NAME_LENGTH = 30;
const MAX_TEXT_LENGTH = 1000;
const MAX_MODEL_LENGTH = 60;

/** Returns null when the feedback is empty, too long, or not sent by the app. */
function parseFeedback(text) {
  try {
    const { id, kind, name, text: message, version, model } = JSON.parse(text);
    const feedback = { phone: id, kind, name: name.trim(), text: message.trim(), version, model: model.trim() };
    const isValid =
      PHONE_ID.test(id) && KINDS.includes(kind) && VERSION.test(version) && feedback.text &&
      [...feedback.name].length <= MAX_NAME_LENGTH && [...feedback.text].length <= MAX_TEXT_LENGTH &&
      feedback.model.length <= MAX_MODEL_LENGTH;
    return isValid ? feedback : null;
  } catch {
    return null;
  }
}

/** Ideas and problems that people send from the app's settings. */
const createFeedback = (options) => createInbox({ ...options, name: "feedback", maxPerPhone: MAX_PER_PHONE_AND_DAY });

module.exports = { createFeedback, parseFeedback };
