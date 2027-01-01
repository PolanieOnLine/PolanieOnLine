/***************************************************************************
 *                    (C) Copyright 2026 - PolanieOnLine                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.client.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Color;
import java.awt.event.ActionEvent;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicPanelUI;

import games.stendhal.client.ClientLanguage;
import games.stendhal.common.MarkedScrollLabel;

/** Editable content of the small in-game scroll naming window. */
final class MarkedScrollLabelEditor extends JPanel {
	private static final long serialVersionUID = 1L;
	final JTextField labelField = new JTextField(18);
	final JButton save = new JButton(ClientLanguage.getText("Zapisz"));
	final JButton cancel = new JButton(ClientLanguage.getText("Anuluj"));

	MarkedScrollLabelEditor(final String label, final Consumer<String> submit, final Runnable close) {
		super(new BorderLayout(0, 6));
		setUI(new BasicPanelUI());
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		labelField.setText(label);
		labelField.getAccessibleContext().setAccessibleName(ClientLanguage.getText("Nazwa zwoju"));
		UiTranslation.preserve(labelField);
		add(labelField, BorderLayout.CENTER);
		final Border fieldBorder = labelField.getBorder();
		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
		buttons.setUI(new BasicPanelUI());
		buttons.setOpaque(false);
		buttons.setBorder(BorderFactory.createEmptyBorder());
		buttons.add(save);
		buttons.add(Box.createHorizontalStrut(4));
		buttons.add(cancel);
		add(buttons, BorderLayout.SOUTH);
		save.addActionListener(event -> {
			final String raw = labelField.getText();
			if (!MarkedScrollLabel.isValid(raw)) {
				labelField.setToolTipText(ClientLanguage.getText(
						"Limit nazwy to 32 znaki. Nazwa nie może zawierać < > # § ani znaków sterujących."));
				labelField.setBorder(BorderFactory.createCompoundBorder(
						BorderFactory.createLineBorder(new Color(210, 80, 80)), fieldBorder));
				labelField.requestFocusInWindow();
				return;
			}
			submit.accept(raw);
			close.run();
		});
		cancel.addActionListener(event -> close.run());
		labelField.addActionListener(event -> save.doClick());
		getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "cancel");
		getActionMap().put("cancel", new AbstractAction() {
			@Override public void actionPerformed(final ActionEvent event) {
				close.run();
			}
		});
	}
}
