"use strict";

const token = decodeURIComponent(location.hash.slice(1));
history.replaceState(null, "", location.pathname);

const ui = Object.fromEntries([
  "app", "connectionLabel", "lawName", "lawScope", "lawTrigger", "validateButton",
  "dryRunButton", "saveButton", "paletteSearch", "roleFilters", "palette",
  "paletteCount", "canvasViewport", "canvas", "zoomOut", "zoomReset", "zoomIn",
  "zoomLabel", "fitCanvas", "inspector", "status", "statusText", "metrics",
  "advancedButton", "jsonDialog", "lawJson", "applyJson", "toast"
].map(id => [id, document.getElementById(id)]));

const ROLE_LABELS = {
  all: "All", trigger: "Events", target_selector: "Targets", target_modifier: "Target algebra",
  condition: "Conditions", flow: "Flow", action: "Results", world_rule: "World rules"
};
const MATCHER_TYPES = ["player_uuid", "player_name", "entity_uuid", "entity_type",
  "entity_tag", "custom_name", "team", "owner"];

let serverState = null;
let law = null;
let catalog = [];
let catalogById = new Map();
let selected = null;
let activeRole = "all";
let zoom = 1;
let dirty = false;
let dragPayload = null;
let lastVersion = -1;
let issueIds = new Set();
let toastTimer = 0;
let polling = false;
let pendingClientAction = null;

function el(tag, className, text) {
  const element = document.createElement(tag);
  if (className) element.className = className;
  if (text !== undefined) element.textContent = text;
  return element;
}

function deepClone(value) {
  return JSON.parse(JSON.stringify(value));
}

function ensureLawShape() {
  law.Name ??= "Untitled Universal Law";
  law.Scope ??= "personal";
  law.Body = Array.isArray(law.Body) ? law.Body : [];
  law.Trigger = nodeShape(law.Trigger || {Type: "minefinity_gauntlet:manual"});
  law.Exceptions ??= {};
  law.Exceptions.OwnerMode ??= "none";
  law.Exceptions.ExcludeAllFullGauntletHolders ??= false;
  law.Exceptions.ExactMatchers = Array.isArray(law.Exceptions.ExactMatchers)
    ? law.Exceptions.ExactMatchers : [];
  walkSequences(law.Body, nodeShape);
}

function nodeShape(node) {
  node.Type ??= "minefinity_gauntlet:invalid_node";
  node.Parameters = isObject(node.Parameters) ? node.Parameters : {};
  node.Children = Array.isArray(node.Children) ? node.Children : [];
  node.Otherwise = Array.isArray(node.Otherwise) ? node.Otherwise : [];
  node.ElseIfBranches = Array.isArray(node.ElseIfBranches) ? node.ElseIfBranches : [];
  for (const branch of node.ElseIfBranches) {
    branch.Condition = nodeShape(branch.Condition || {Type: "minefinity_gauntlet:condition_chance"});
    branch.Body = Array.isArray(branch.Body) ? branch.Body : [];
    walkSequences(branch.Body, nodeShape);
  }
  walkSequences(node.Children, nodeShape);
  walkSequences(node.Otherwise, nodeShape);
  return node;
}

function walkSequences(sequence, visitor) {
  for (const node of sequence) visitor(node);
}

function descriptor(type) {
  return catalogById.get(type) || {
    id: type || "minefinity_gauntlet:invalid_node", label: humanize(type || "Invalid node"),
    role: "action", branchPolicy: "sequence", theme: "infinity", danger: false,
    description: "Unknown node. Minecraft's validator will reject unsupported stable IDs.", parameters: []
  };
}

function humanize(id) {
  const path = String(id).split(":").pop().replace(/^(target|condition|flow|law_rule)_/, "");
  return path.split("_").filter(Boolean).map(word => word[0].toUpperCase() + word.slice(1)).join(" ");
}

function isObject(value) {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}

async function api(path, options = {}) {
  const response = await fetch(path, {
    ...options,
    cache: "no-store",
    headers: {"X-Law-Editor-Token": token, "Content-Type": "application/json", ...(options.headers || {})}
  });
  const payload = await response.json().catch(() => ({message: `HTTP ${response.status}`}));
  if (!response.ok) throw new Error(payload.message || `HTTP ${response.status}`);
  return payload;
}

async function pollState() {
  if (polling) return;
  polling = true;
  try {
    const incoming = await api("/api/state");
    applyServerState(incoming);
  } catch (error) {
    setStatus(error.message, "error");
    ui.connectionLabel.textContent = "Disconnected — reopen the slot from Minecraft";
    setButtonsPending(true);
  } finally {
    polling = false;
  }
}

function applyServerState(incoming) {
  const firstLoad = !law;
  serverState = incoming;
  if (firstLoad) {
    law = incoming.law;
    catalog = incoming.catalog || [];
    catalogById = new Map(catalog.map(item => [item.id, item]));
    ensureLawShape();
    selected = {kind: "node", node: law.Trigger, fixed: true};
    bindHeader();
    renderRoleFilters();
    renderPalette();
    renderAll();
    ui.app.classList.remove("loading");
  }
  ui.connectionLabel.textContent = `Slot ${incoming.slot} • revision ${incoming.expectedRevision} • local secure bridge`;
	if (pendingClientAction && incoming.pending === "none") {
		if (pendingClientAction === "save" && incoming.statusKind === "success") dirty = false;
		pendingClientAction = null;
	}
  setStatus(incoming.status, incoming.statusKind);
  setButtonsPending(incoming.pending !== "none");
  if (incoming.version !== lastVersion) {
    lastVersion = incoming.version;
    readIssues(incoming.response);
    if (!firstLoad) {
      renderCanvas();
      renderInspector();
      renderMetrics();
    }
  }
}

function bindHeader() {
  ui.lawName.value = law.Name || "";
  ui.lawScope.value = law.Scope || "personal";
  const triggers = catalog.filter(item => item.role === "trigger");
  ui.lawTrigger.replaceChildren(...triggers.map(item => {
    const option = el("option", "", item.label);
    option.value = item.id;
    return option;
  }));
  ui.lawTrigger.value = law.Trigger.Type;

  ui.lawName.addEventListener("input", () => { law.Name = ui.lawName.value; changed(); });
  ui.lawScope.addEventListener("change", () => { law.Scope = ui.lawScope.value; changed(); });
  ui.lawTrigger.addEventListener("change", () => {
    law.Trigger = createNode(descriptor(ui.lawTrigger.value));
    selected = {kind: "node", node: law.Trigger, fixed: true};
    changed(true);
  });
}

function renderAll() {
  renderCanvas();
  renderInspector();
  renderMetrics();
}

function renderRoleFilters() {
  const roles = ["all", ...new Set(catalog.map(item => item.role))];
  ui.roleFilters.replaceChildren(...roles.map(role => {
    const button = el("button", `role-chip${role === activeRole ? " active" : ""}`, ROLE_LABELS[role] || humanize(role));
    button.addEventListener("click", () => { activeRole = role; renderRoleFilters(); renderPalette(); });
    return button;
  }));
}

function renderPalette() {
  const search = ui.paletteSearch.value.trim().toLowerCase();
  const shown = catalog.filter(item => item.role !== "trigger")
    .filter(item => activeRole === "all" || item.role === activeRole)
    .filter(item => !search || `${item.label} ${item.description} ${item.id} ${item.role}`.toLowerCase().includes(search));
  ui.paletteCount.textContent = `${shown.length}/${catalog.filter(item => item.role !== "trigger").length}`;
  ui.palette.replaceChildren(...shown.map(item => {
    const card = el("article", "palette-card");
    card.dataset.theme = item.theme;
    card.draggable = true;
    const title = el("strong", "", item.label);
    const role = el("span", "role-badge", ROLE_LABELS[item.role] || humanize(item.role));
    const description = el("p", "", item.description);
    const id = el("code", "", item.id);
    card.append(title, role, description, id);
    card.title = "Click to add after the selected node, or drag into a branch drop zone.";
    card.addEventListener("click", () => addAfterSelection(item));
    card.addEventListener("dragstart", event => {
      dragPayload = {kind: "new", definition: item};
      event.dataTransfer.effectAllowed = "copy";
      event.dataTransfer.setData("text/plain", item.id);
    });
    card.addEventListener("dragend", () => { dragPayload = null; clearDropHighlights(); });
    return card;
  }));
}

function renderCanvas() {
  if (!law) return;
  const root = el("div", "root-stack");
  root.append(fixedCard("WHEN", law.Trigger, "trigger"));
  root.append(exceptionCard());
  const rootSequence = sequenceView(law.Body, "ROOT PROCEDURE", true);
  root.append(rootSequence);
  ui.canvas.replaceChildren(root);
  ui.canvas.style.zoom = zoom;
  ui.zoomLabel.textContent = `${Math.round(zoom * 100)}%`;
}

function fixedCard(prefix, node, kind) {
  const wrap = el("div", "node-wrap root-card");
  const card = nodeCard(node, {fixed: true, prefix, kind});
  wrap.append(card);
  return wrap;
}

function exceptionCard() {
  const wrap = el("div", "node-wrap root-card");
  const policy = law.Exceptions;
  const card = el("article", `node-card shield-card${selected?.kind === "exceptions" ? " selected" : ""}`);
  card.dataset.theme = "infinity";
  const head = el("div", "node-head");
  head.append(el("span", "role-badge", "EXCEPT"), el("strong", "", "Global exception shield"));
  card.append(head, el("div", "node-summary", `${humanize(policy.OwnerMode)} • ${policy.ExactMatchers.length} exact matcher${policy.ExactMatchers.length === 1 ? "" : "s"}`));
  card.addEventListener("click", () => { selected = {kind: "exceptions"}; renderAll(); });
  wrap.append(card);
  return wrap;
}

function sequenceView(sequence, label, root = false) {
  const container = el("div", `sequence${root ? " root-sequence" : ""}`);
  if (sequence.length === 0) container.append(dropZone(sequence, 0, `Drop into ${label}`));
  sequence.forEach((node, index) => {
    container.append(dropZone(sequence, index, "Insert before"));
    container.append(nodeView(node, sequence, index));
  });
  if (sequence.length) container.append(dropZone(sequence, sequence.length, `Add to ${label}`));
  return container;
}

function nodeView(node, parent, index) {
  nodeShape(node);
  const wrap = el("div", "node-wrap");
  wrap.append(nodeCard(node, {parent, index}));
  const def = descriptor(node.Type);
  const showBranches = def.branchPolicy === "conditional" || def.branchPolicy === "delayed"
    || node.Children.length || node.ElseIfBranches.length || node.Otherwise.length;
  if (showBranches) {
    const branches = el("div", "branches");
    branches.append(branchView("THEN", node.Children));
    node.ElseIfBranches.forEach((branch, branchIndex) => {
      const pane = el("div", "branch");
      pane.append(el("span", "branch-label", `ELSE IF ${branchIndex + 1}`));
      const actions = el("div", "branch-actions");
      const up = el("button", "", "↑");
      const down = el("button", "", "↓");
      const remove = el("button", "", "×");
      up.title = "Move Else If earlier";
      down.title = "Move Else If later";
      remove.title = "Remove this Else If gate and body";
      up.disabled = branchIndex === 0;
      down.disabled = branchIndex === node.ElseIfBranches.length - 1;
      up.addEventListener("click", event => { event.stopPropagation(); swap(node.ElseIfBranches, branchIndex, branchIndex - 1); changed(true); });
      down.addEventListener("click", event => { event.stopPropagation(); swap(node.ElseIfBranches, branchIndex, branchIndex + 1); changed(true); });
      remove.addEventListener("click", event => { event.stopPropagation(); node.ElseIfBranches.splice(branchIndex, 1); selected = {kind: "node", node}; changed(true); });
      actions.append(up, down, remove);
      pane.append(actions);
      pane.append(nodeCard(branch.Condition, {elseIf: true, owner: node, branch, prefix: "IF"}));
      pane.append(sequenceView(branch.Body, "ELSE IF BODY"));
      branches.append(pane);
    });
    if (def.branchPolicy === "conditional" || node.Otherwise.length)
      branches.append(branchView("ELSE", node.Otherwise));
    wrap.append(branches);
  }
  return wrap;
}

function branchView(label, sequence) {
  const pane = el("div", "branch");
  pane.append(el("span", "branch-label", label));
  pane.append(sequenceView(sequence, label));
  return pane;
}

function nodeCard(node, context) {
  const def = descriptor(node.Type);
  const isSelected = selected?.node === node;
  const card = el("article", `node-card${isSelected ? " selected" : ""}${issueIds.has(identityKey(node)) ? " has-error" : ""}`);
  card.dataset.theme = def.theme;
  card.draggable = !context.fixed && !context.elseIf;
  const head = el("div", "node-head");
  if (context.prefix) head.append(el("span", "role-badge", context.prefix));
  head.append(el("strong", "", def.label));
  if (def.danger) head.append(el("span", "danger-badge", def.role === "world_rule" ? "WORLD" : "DANGER"));
  if (!context.fixed && !context.elseIf) {
    const tools = el("div", "node-tools");
    const up = el("button", "", "↑");
    const down = el("button", "", "↓");
    const copy = el("button", "", "⧉");
    up.title = "Move up"; down.title = "Move down"; copy.title = "Duplicate subtree";
    up.disabled = context.index === 0;
    down.disabled = context.index === context.parent.length - 1;
    up.addEventListener("click", event => { event.stopPropagation(); swap(context.parent, context.index, context.index - 1); changed(true); });
    down.addEventListener("click", event => { event.stopPropagation(); swap(context.parent, context.index, context.index + 1); changed(true); });
    copy.addEventListener("click", event => { event.stopPropagation(); const clone = deepClone(node); stripIds(clone); context.parent.splice(context.index + 1, 0, clone); selected = {kind: "node", node: clone}; changed(true); });
    tools.append(up, down, copy);
    head.append(tools);
  }
  card.append(head, el("div", "node-summary", parameterSummary(node, def)), el("code", "", def.id));
  card.addEventListener("click", event => {
    event.stopPropagation();
    selected = context.elseIf
      ? {kind: "else_if", node, owner: context.owner, branch: context.branch}
      : {kind: "node", node, fixed: !!context.fixed};
    renderAll();
  });
  if (card.draggable) {
    card.addEventListener("dragstart", event => {
      dragPayload = {kind: "existing", node};
      card.classList.add("dragging");
      event.dataTransfer.effectAllowed = "move";
      event.dataTransfer.setData("text/plain", node.Type);
      event.stopPropagation();
    });
    card.addEventListener("dragend", () => { dragPayload = null; card.classList.remove("dragging"); clearDropHighlights(); });
  }
  return card;
}

function dropZone(sequence, index, label) {
  const zone = el("div", `drop-zone${sequence.length === 0 ? " empty" : ""}`, label);
  zone.addEventListener("dragover", event => {
    if (!dragPayload || !canDrop(dragPayload, sequence)) return;
    event.preventDefault();
    event.dataTransfer.dropEffect = dragPayload.kind === "new" ? "copy" : "move";
    zone.classList.add("drag-over");
  });
  zone.addEventListener("dragleave", () => zone.classList.remove("drag-over"));
  zone.addEventListener("drop", event => {
    event.preventDefault();
    zone.classList.remove("drag-over");
    performDrop(sequence, index);
  });
  return zone;
}

function canDrop(payload, sequence) {
  if (payload.kind === "new") return payload.definition.role !== "trigger";
  return payload.node && !containsSequence(payload.node, sequence);
}

function performDrop(sequence, index) {
  if (!dragPayload || !canDrop(dragPayload, sequence)) return;
  let node;
  if (dragPayload.kind === "new") {
    node = createNode(dragPayload.definition);
  } else {
    node = dragPayload.node;
    const location = findLocation(node);
    if (!location) return;
    if (location.sequence === sequence && location.index < index) index--;
    location.sequence.splice(location.index, 1);
  }
  sequence.splice(Math.max(0, Math.min(index, sequence.length)), 0, node);
  selected = {kind: "node", node};
  dragPayload = null;
  changed(true);
}

function containsSequence(node, target) {
  if (node.Children === target || node.Otherwise === target) return true;
  if (node.Children.some(child => containsSequence(child, target))) return true;
  if (node.Otherwise.some(child => containsSequence(child, target))) return true;
  for (const branch of node.ElseIfBranches) {
    if (branch.Body === target || containsSequence(branch.Condition, target)) return true;
    if (branch.Body.some(child => containsSequence(child, target))) return true;
  }
  return false;
}

function clearDropHighlights() {
  document.querySelectorAll(".drag-over").forEach(item => item.classList.remove("drag-over"));
}

function addAfterSelection(definition) {
  if (definition.role === "trigger") return;
  const node = createNode(definition);
  const location = selected?.node ? findLocation(selected.node) : null;
  if (location) location.sequence.splice(location.index + 1, 0, node);
  else law.Body.push(node);
  selected = {kind: "node", node};
  changed(true);
}

function createNode(definition) {
  const node = {Type: definition.id, Parameters: {}, Children: [], ElseIfBranches: [], Otherwise: []};
  for (const parameter of definition.parameters || []) {
    if (parameter.type === "matcher") {
      if (parameter.required) node.Parameters[parameter.key] = {Type: "entity_type", Value: "minecraft:pig"};
    } else if (parameter.default !== undefined && parameter.default !== "" || parameter.required) {
      node.Parameters[parameter.key] = deepClone(parameter.default ?? "");
    }
  }
  return node;
}

function findLocation(target) {
  return findInSequence(law.Body, target);
}

function findInSequence(sequence, target) {
  for (let index = 0; index < sequence.length; index++) {
    const node = sequence[index];
    if (node === target) return {sequence, index};
    let found = findInSequence(node.Children, target) || findInSequence(node.Otherwise, target);
    if (found) return found;
    for (const branch of node.ElseIfBranches) {
      found = findInSequence(branch.Body, target);
      if (found) return found;
    }
  }
  return null;
}

function stripIds(node) {
  delete node.NodeId; delete node.ThenBranchId; delete node.ElseBranchId;
  for (const child of node.Children || []) stripIds(child);
  for (const child of node.Otherwise || []) stripIds(child);
  for (const branch of node.ElseIfBranches || []) {
    delete branch.BranchId;
    stripIds(branch.Condition);
    for (const child of branch.Body || []) stripIds(child);
  }
}

function swap(array, a, b) {
  if (a < 0 || b < 0 || a >= array.length || b >= array.length) return;
  [array[a], array[b]] = [array[b], array[a]];
}

function parameterSummary(node, def) {
  const values = (def.parameters || []).slice(0, 2).map(param => {
    const value = node.Parameters?.[param.key];
    if (isObject(value) && value.Type) return `${param.label}: ${value.Type}=${value.Value || "?"}`;
    return value === undefined ? null : `${param.label}: ${String(value)}`;
  }).filter(Boolean);
  return values.length ? values.join(" • ") : ROLE_LABELS[def.role] || humanize(def.role);
}

function renderInspector() {
  ui.inspector.replaceChildren();
  if (!selected) {
    ui.inspector.append(el("p", "empty-inspector", "Select a node to edit its parameters. Drag palette cards into the canvas to build the law."));
    return;
  }
  if (selected.kind === "exceptions") {
    renderExceptionInspector();
    return;
  }
  renderNodeInspector(selected.node, selected);
}

function renderNodeInspector(node, context) {
  const def = descriptor(node.Type);
  const header = el("div", "inspector-header");
  const badgeLine = el("div", "button-row");
  badgeLine.append(el("span", "role-badge", ROLE_LABELS[def.role] || humanize(def.role)));
  if (def.danger) badgeLine.append(el("span", "danger-badge", def.role === "world_rule" ? "WORLD OVERRIDE" : "DESTRUCTIVE"));
  header.append(badgeLine, el("h2", "", def.label), el("code", "", def.id), el("p", "", def.description));
  ui.inspector.append(header);

  const parameters = el("section", "");
  for (const spec of def.parameters || []) parameters.append(parameterField(node, spec));
  if (!(def.parameters || []).length)
    parameters.append(el("p", "empty-inspector", "This node has no catalog-declared fields. Runtime defaults apply; Advanced parameters remain available below."));
  ui.inspector.append(parameters);

  if (def.branchPolicy === "conditional" && context.kind !== "else_if") {
    const branchSection = el("section", "inspector-section");
    branchSection.append(el("h3", "", "Conditional branches"));
    const selector = el("select", "");
    const conditions = catalog.filter(item => item.role === "condition");
    selector.append(...conditions.map(item => { const option = el("option", "", item.label); option.value = item.id; return option; }));
    const add = el("button", "primary", "+ Add Else If");
    add.addEventListener("click", () => {
      node.ElseIfBranches.push({Condition: createNode(descriptor(selector.value)), Body: []});
      changed(true);
    });
    branchSection.append(selector, el("div", "button-row"));
    branchSection.lastElementChild.append(add);
    ui.inspector.append(branchSection);
  }

  const raw = el("section", "inspector-section");
  raw.append(el("h3", "", "Advanced parameters"));
  const textarea = el("textarea", "raw-parameters");
  textarea.value = JSON.stringify(node.Parameters || {}, null, 2);
  const apply = el("button", "secondary", "Apply parameter JSON");
  apply.addEventListener("click", () => {
    try {
      const parsed = JSON.parse(textarea.value);
      if (!isObject(parsed)) throw new Error("Parameters must be an object.");
      node.Parameters = parsed;
      changed(true);
      toast("Parameter JSON applied.");
    } catch (error) { toast(error.message, true); }
  });
  raw.append(textarea, el("div", "button-row"));
  raw.lastElementChild.append(apply);
  ui.inspector.append(raw);

  const structure = el("section", "inspector-section");
  structure.append(el("h3", "", "Structure"));
  const buttons = el("div", "button-row");
  if (!context.fixed && context.kind !== "else_if") {
    const duplicate = el("button", "", "Duplicate subtree");
    duplicate.addEventListener("click", () => {
      const location = findLocation(node); if (!location) return;
      const clone = deepClone(node); stripIds(clone);
      location.sequence.splice(location.index + 1, 0, clone); selected = {kind: "node", node: clone}; changed(true);
    });
    const removeOnly = el("button", "danger", "Remove node only");
    removeOnly.addEventListener("click", () => removeNodeOnly(node));
    const removeTree = el("button", "danger", "Remove subtree");
    removeTree.addEventListener("click", () => removeSubtree(node));
    buttons.append(duplicate, removeOnly, removeTree);
  } else if (context.kind === "else_if") {
    const removeBranch = el("button", "danger", "Remove Else If branch");
    removeBranch.addEventListener("click", () => {
      const index = context.owner.ElseIfBranches.indexOf(context.branch);
      if (index >= 0) context.owner.ElseIfBranches.splice(index, 1);
      selected = {kind: "node", node: context.owner}; changed(true);
    });
    buttons.append(removeBranch);
  } else {
    buttons.append(el("p", "empty-inspector", "The trigger is a fixed root card. Choose its type from the header."));
  }
  structure.append(buttons);
  ui.inspector.append(structure);

  renderValidationIssues(node);
}

function parameterField(node, spec) {
  const field = el("label", `field${spec.type === "boolean" ? " checkbox" : ""}`);
  const parameters = node.Parameters ??= {};
  let value = parameters[spec.key];
  if (value === undefined) value = deepClone(spec.default ?? "");
  if (spec.type === "boolean") {
    const input = document.createElement("input");
    input.type = "checkbox"; input.checked = Boolean(value);
    input.addEventListener("change", () => { parameters[spec.key] = input.checked; changed(); });
    field.append(input, el("span", "", spec.label));
    return field;
  }
  field.append(document.createTextNode(spec.label));
  let input;
  if (spec.type === "choice") {
    input = el("select", "");
    input.append(...(spec.choices || []).map(choice => { const option = el("option", "", humanize(choice)); option.value = choice; return option; }));
    input.value = value;
  } else if (spec.type === "matcher") {
    return matcherField(parameters, spec);
  } else {
    input = document.createElement("input");
    input.type = spec.type === "integer" || spec.type === "decimal" ? "number" : "text";
    if (input.type === "number") {
      input.min = spec.minimum; input.max = spec.maximum; input.step = spec.type === "integer" ? "1" : "any";
    }
    if (spec.maxLength) input.maxLength = spec.maxLength;
    input.value = value;
  }
  input.addEventListener("change", () => {
    parameters[spec.key] = input.type === "number" ? Number(input.value) : input.value;
    changed(true);
  });
  field.append(input);
  if (spec.type === "integer" || spec.type === "decimal")
    field.append(el("span", "field-hint", `${spec.minimum} to ${spec.maximum}`));
  return field;
}

function matcherField(parameters, spec) {
  const wrapper = el("div", "field");
  const label = el("label", "", spec.label);
  let matcher = isObject(parameters[spec.key]) ? parameters[spec.key] : null;
  if (!matcher) {
    const add = el("button", "secondary", "+ Add matcher filter");
    add.addEventListener("click", () => {
      parameters[spec.key] = {Type: "entity_type", Value: "minecraft:pig"};
      changed(true);
    });
    wrapper.append(label, add);
    return wrapper;
  }
  const row = el("div", "field-row");
  const type = el("select", "");
  type.append(...MATCHER_TYPES.map(value => { const option = el("option", "", humanize(value)); option.value = value; return option; }));
  type.value = matcher.Type || "entity_type";
  const value = document.createElement("input");
  value.type = "text"; value.value = matcher.Value || ""; value.placeholder = "Exact value";
  type.addEventListener("change", () => { matcher.Type = type.value; changed(); });
  value.addEventListener("change", () => { matcher.Value = value.value; changed(); });
  row.append(type, value); wrapper.append(label, row);
  if (!spec.required) {
    const actions = el("div", "button-row");
    const remove = el("button", "danger", "Remove matcher filter");
    remove.addEventListener("click", () => { delete parameters[spec.key]; changed(true); });
    actions.append(remove); wrapper.append(actions);
  }
  return wrapper;
}

function renderExceptionInspector() {
  const policy = law.Exceptions;
  const header = el("div", "inspector-header");
  header.append(el("span", "role-badge", "GLOBAL"), el("h2", "", "Exception shield"),
    el("p", "", "These exclusions are applied immediately before every law result, regardless of target-stack placement."));
  ui.inspector.append(header);

  const mode = el("label", "field", "Owner immunity");
  const select = el("select", "");
  ["none", "while_holding_full_gauntlet", "while_carrying_full_gauntlet"].forEach(value => {
    const option = el("option", "", humanize(value)); option.value = value; select.append(option);
  });
  select.value = policy.OwnerMode;
  select.addEventListener("change", () => { policy.OwnerMode = select.value; changed(true); });
  mode.append(select); ui.inspector.append(mode);

  const holders = el("label", "field checkbox");
  const checkbox = document.createElement("input"); checkbox.type = "checkbox"; checkbox.checked = !!policy.ExcludeAllFullGauntletHolders;
  checkbox.addEventListener("change", () => { policy.ExcludeAllFullGauntletHolders = checkbox.checked; changed(true); });
  holders.append(checkbox, el("span", "", "Exclude every full-gauntlet holder"));
  ui.inspector.append(holders);

  const section = el("section", "inspector-section");
  section.append(el("h3", "", "Exact entity and player exceptions"));
  policy.ExactMatchers.forEach((matcher, index) => {
    const row = el("div", "exception-row");
    const fields = el("div", "field-row");
    const type = el("select", "");
    type.append(...MATCHER_TYPES.map(value => { const option = el("option", "", humanize(value)); option.value = value; return option; }));
    type.value = matcher.Type || "entity_type";
    const value = document.createElement("input"); value.value = matcher.Value || ""; value.placeholder = "Exact value";
    type.addEventListener("change", () => { matcher.Type = type.value; changed(); });
    value.addEventListener("change", () => { matcher.Value = value.value; changed(); });
    fields.append(type, value);
    const actions = el("div", "button-row");
    const remove = el("button", "danger", "Remove");
    remove.addEventListener("click", () => { policy.ExactMatchers.splice(index, 1); changed(true); });
    actions.append(remove); row.append(fields, actions); section.append(row);
  });
  const add = el("button", "primary", "+ Exact exception");
  add.addEventListener("click", () => { policy.ExactMatchers.push({Type: "entity_type", Value: "minecraft:pig"}); changed(true); });
  const actions = el("div", "button-row"); actions.append(add); section.append(actions);
  ui.inspector.append(section);
}

function removeSubtree(node) {
  const location = findLocation(node); if (!location) return;
  location.sequence.splice(location.index, 1);
  selected = {kind: "exceptions"}; changed(true);
}

function removeNodeOnly(node) {
  const location = findLocation(node); if (!location) return;
  const promoted = [...node.Children];
  for (const branch of node.ElseIfBranches) {
    const condition = branch.Condition;
    condition.Children = [...condition.Children, ...branch.Body];
    promoted.push(condition);
  }
  promoted.push(...node.Otherwise);
  location.sequence.splice(location.index, 1, ...promoted);
  selected = promoted.length ? {kind: "node", node: promoted[0]} : {kind: "exceptions"};
  changed(true);
}

function readIssues(response) {
  issueIds = new Set();
  const issues = Array.isArray(response?.Issues) ? response.Issues : [];
  for (const issue of issues) if (issue.NodeId) issueIds.add(JSON.stringify(issue.NodeId));
}

function identityKey(node) {
  return node?.NodeId ? JSON.stringify(node.NodeId) : "";
}

function renderValidationIssues(node) {
  const issues = Array.isArray(serverState?.response?.Issues) ? serverState.response.Issues : [];
  const key = identityKey(node);
  const relevant = issues.filter(issue => issue.NodeId && JSON.stringify(issue.NodeId) === key);
  if (!relevant.length) return;
  const section = el("section", "inspector-section");
  section.append(el("h3", "", "Server validation"));
  for (const issue of relevant) {
    const row = el("div", "exception-row");
    row.append(el("span", issue.Severity === "ERROR" ? "danger-badge" : "role-badge", issue.Severity || "ISSUE"),
      el("p", "empty-inspector", issue.Message || issue.Code || "Validation issue"));
    section.append(row);
  }
  ui.inspector.append(section);
}

function changed(structural = false) {
  dirty = true;
  setStatus("Unsaved browser changes. Validate or save when ready.", "ready");
  if (structural) renderAll(); else renderMetrics();
}

function countNodes(sequence) {
  let count = 0;
  for (const node of sequence) {
    count++;
    count += countNodes(node.Children) + countNodes(node.Otherwise);
    for (const branch of node.ElseIfBranches) count += 1 + countNodes(branch.Body);
  }
  return count;
}

function countActions(sequence) {
  let count = 0;
  for (const node of sequence) {
    const role = descriptor(node.Type).role;
    if (role === "action" || role === "world_rule") count++;
    count += countActions(node.Children) + countActions(node.Otherwise);
    for (const branch of node.ElseIfBranches) count += countActions(branch.Body);
  }
  return count;
}

function renderMetrics() {
  ui.metrics.textContent = `${countNodes(law.Body)}/128 nodes • ${countActions(law.Body)}/64 results${dirty ? " • unsaved" : ""}`;
}

function setStatus(message, kind = "ready") {
  ui.status.className = `status ${kind || "ready"}`;
  ui.statusText.textContent = message || "Ready";
}

function setButtonsPending(pending) {
  ui.validateButton.disabled = pending;
  ui.dryRunButton.disabled = pending;
  ui.saveButton.disabled = pending;
}

async function sendOperation(action) {
  try {
		pendingClientAction = action;
    setButtonsPending(true);
    setStatus(action === "save" ? "Saving through Minecraft…" : action === "dry_run" ? "Running dry run…" : "Validating…", "working");
    await api("/api/action", {method: "POST", body: JSON.stringify({action, law})});
    renderMetrics();
    await pollState();
  } catch (error) {
		pendingClientAction = null;
    setStatus(error.message, "error");
    setButtonsPending(false);
  }
}

function toast(message, error = false) {
  clearTimeout(toastTimer);
  ui.toast.textContent = message;
  ui.toast.style.borderColor = error ? "#7d2c39" : "#46506a";
  ui.toast.classList.add("show");
  toastTimer = setTimeout(() => ui.toast.classList.remove("show"), 2600);
}

function setZoom(next) {
  zoom = Math.max(.55, Math.min(1.65, next));
  renderCanvas();
}

ui.paletteSearch.addEventListener("input", renderPalette);
ui.validateButton.addEventListener("click", () => sendOperation("validate"));
ui.dryRunButton.addEventListener("click", () => sendOperation("dry_run"));
ui.saveButton.addEventListener("click", () => sendOperation("save"));
ui.zoomOut.addEventListener("click", () => setZoom(zoom - .1));
ui.zoomIn.addEventListener("click", () => setZoom(zoom + .1));
ui.zoomReset.addEventListener("click", () => setZoom(1));
ui.fitCanvas.addEventListener("click", () => { ui.canvasViewport.scrollTo({left: 0, top: 0, behavior: "smooth"}); setZoom(1); });
ui.canvasViewport.addEventListener("wheel", event => {
  if (!event.ctrlKey) return;
  event.preventDefault();
  setZoom(zoom + (event.deltaY < 0 ? .08 : -.08));
}, {passive: false});

let pan = null;
ui.canvasViewport.addEventListener("pointerdown", event => {
  if (event.button !== 1 && event.target !== ui.canvasViewport && event.target !== ui.canvas) return;
  pan = {x: event.clientX, y: event.clientY, left: ui.canvasViewport.scrollLeft, top: ui.canvasViewport.scrollTop};
  ui.canvasViewport.classList.add("panning");
  ui.canvasViewport.setPointerCapture(event.pointerId);
});
ui.canvasViewport.addEventListener("pointermove", event => {
  if (!pan) return;
  ui.canvasViewport.scrollLeft = pan.left - (event.clientX - pan.x);
  ui.canvasViewport.scrollTop = pan.top - (event.clientY - pan.y);
});
ui.canvasViewport.addEventListener("pointerup", event => {
  if (!pan) return;
  pan = null; ui.canvasViewport.classList.remove("panning"); ui.canvasViewport.releasePointerCapture(event.pointerId);
});

ui.advancedButton.addEventListener("click", () => {
  ui.lawJson.value = JSON.stringify(law, null, 2);
  ui.jsonDialog.showModal();
});
ui.applyJson.addEventListener("click", event => {
  event.preventDefault();
  try {
    const parsed = JSON.parse(ui.lawJson.value);
    if (!isObject(parsed)) throw new Error("The complete law must be a JSON object.");
    law = parsed; ensureLawShape(); selected = {kind: "node", node: law.Trigger, fixed: true};
    ui.lawName.value = law.Name || ""; ui.lawScope.value = law.Scope || "personal"; ui.lawTrigger.value = law.Trigger.Type;
    ui.jsonDialog.close(); changed(true); toast("Complete law JSON applied.");
  } catch (error) { toast(error.message, true); }
});

window.addEventListener("keydown", event => {
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "s") {
    event.preventDefault(); if (!ui.saveButton.disabled) sendOperation("save");
  }
  if (event.key === "Delete" && selected?.kind === "node" && !selected.fixed && document.activeElement?.tagName !== "INPUT" && document.activeElement?.tagName !== "TEXTAREA")
    removeSubtree(selected.node);
});

pollState();
setInterval(pollState, 700);
