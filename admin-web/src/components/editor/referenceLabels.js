export function referenceLabelMap(references = []) {
  return new Map(references.map((reference, index) => [String(reference.id), index + 1]))
}

export function citationLabel(referenceId, references = []) {
  const number = referenceLabelMap(references).get(String(referenceId))
  return number ? `[${number}]` : '[?]'
}
